package ku.restaurant;

import jakarta.servlet.http.Cookie;
import ku.restaurant.entity.User;
import ku.restaurant.repository.RestaurantRepository;
import ku.restaurant.repository.UserRepository;
import ku.restaurant.security.SecurityConfig;
import ku.restaurant.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class IntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        restaurantRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Cookie signupAndLogin(String name, String username, String password, boolean makeAdmin) throws Exception {
        String signupJson = """
                {"name": "%s", "username": "%s", "password": "%s"}
                """.formatted(name, username, password);

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson))
                .andExpect(status().isOk())
                .andExpect(content().string("User registered successfully!"));

        if (makeAdmin) {
            User user = userRepository.findByUsername(username);
            user.setRole("ROLE_ADMIN");
            userRepository.save(user);
        }

        String loginJson = """
                {"username": "%s", "password": "%s"}
                """.formatted(username, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Successfully logged in"))
                .andReturn();

        Cookie authCookie = result.getResponse().getCookie(SecurityConfig.AUTH_COOKIE_NAME);
        assertNotNull(authCookie, "Login should set __Host-token cookie");
        assertTrue(authCookie.isHttpOnly());
        assertTrue(authCookie.getSecure());
        return authCookie;
    }

    @Test
    void signupValidationAndDuplicateUsername() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jenny123", "username": "aa", "password": "bb"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").exists())
                .andExpect(jsonPath("$.password").exists())
                .andExpect(jsonPath("$.name").exists());

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jenny", "username": "jenny", "password": "password123"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jenny", "username": "jenny", "password": "password123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Error: Username is already taken!"));
    }

    @Test
    void loginFailuresAndJwtCookieErrors() throws Exception {
        signupAndLogin("Jenny", "jenny", "password123", false);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "jenny", "password": "wrongpassword"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "unknown", "password": "password123"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/restaurants"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/restaurants")
                        .cookie(new Cookie(SecurityConfig.AUTH_COOKIE_NAME, "not-a-valid-jwt")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("Invalid JWT token")));
    }

    @Test
    void meAndLogoutInvalidateToken() throws Exception {
        Cookie userCookie = signupAndLogin("Jenny", "jenny", "password123", false);

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me").cookie(userCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("jenny"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));

        mockMvc.perform(post("/api/auth/logout").cookie(userCookie))
                .andExpect(status().isOk())
                .andExpect(content().string("Logged out"));

        // Reusing the invalidated cookie should now be rejected
        mockMvc.perform(get("/api/restaurants").cookie(userCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rbacRestaurantCrudValidationAndLogging() throws Exception {
        Cookie userCookie = signupAndLogin("Jenny", "jenny", "password123", false);
        Cookie adminCookie = signupAndLogin("Boss", "boss", "supersecret", true);

        mockMvc.perform(get("/api/restaurants").cookie(userCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(post("/api/restaurants")
                        .cookie(userCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 5.0, "location": "Bangkhen"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/restaurants")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 6.0, "location": "Bangkhen"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.rating").exists());

        MvcResult createResult = mockMvc.perform(post("/api/restaurants")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 5.0, "location": "Bangkhen"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Art of Coffee"))
                .andReturn();

        mockMvc.perform(post("/api/restaurants")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 4.5, "location": "Bangkhen"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Restaurant name already exists"));

        mockMvc.perform(get("/api/restaurants/" + UUID.randomUUID()).cookie(userCookie))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Restaurant not found"));

        String body = createResult.getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(put("/api/restaurants")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "name": "Art of Coffee", "rating": 4.8, "location": "KU"}
                                """.formatted(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4.8));

        mockMvc.perform(delete("/api/restaurants/" + id).cookie(adminCookie))
                .andExpect(status().isOk());

        Path logFile = Path.of("log/restaurant-api.log");
        assertTrue(Files.exists(logFile), "Log file should exist");
        String logContent = Files.readString(logFile);
        assertTrue(logContent.contains("ROLE_USER"), "Log should record ROLE_USER on login");
        assertTrue(logContent.contains("ROLE_ADMIN"), "Log should record ROLE_ADMIN on login");
    }

    @Test
    void paginationAndSortingWork() throws Exception {
        Cookie userCookie = signupAndLogin("Jenny", "jenny", "password123", false);
        Cookie adminCookie = signupAndLogin("Boss", "boss", "supersecret", true);

        String[] names = {"Cafe C", "Cafe A", "Cafe B"};
        for (String name : names) {
            mockMvc.perform(post("/api/restaurants")
                            .cookie(adminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name": "%s", "rating": 4.5, "location": "Bangkhen"}
                                    """.formatted(name)))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/restaurants?offset=0&pageSize=2").cookie(userCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Cafe A"))
                .andExpect(jsonPath("$.content[1].name").value("Cafe B"))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mockMvc.perform(get("/api/restaurants?offset=1&pageSize=2&sortBy=name").cookie(userCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Cafe C"));
    }

    @Test
    void userNameIsEncryptedInDatabaseAndDecryptedOnRead() throws Exception {
        signupAndLogin("Jenny", "jenny", "password123", false);

        String rawDbName = jdbcTemplate.queryForObject(
                "SELECT name FROM user_info WHERE username = 'jenny'",
                String.class
        );
        assertNotEquals("Jenny", rawDbName, "Name in database should be encrypted");

        User user = userRepository.findByUsername("jenny");
        assertEquals("Jenny", user.getName(), "Name read through JPA should be decrypted");
    }

    @Test
    void googleOAuthInvalidTokenAndUserProvisioning() throws Exception {
        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"credential": "invalid-google-token"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("Invalid")));

        User googleUser = userService.findOrCreateGoogleUser("student@ku.th", "KU Student");
        assertEquals("student@ku.th", googleUser.getUsername());
        assertEquals("ROLE_USER", googleUser.getRole());
        assertEquals("GOOGLE", googleUser.getProvider());
    }
}
