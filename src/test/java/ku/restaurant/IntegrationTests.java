package ku.restaurant;

import ku.restaurant.entity.User;
import ku.restaurant.repository.RestaurantRepository;
import ku.restaurant.repository.UserRepository;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    private String signupAndLogin(String name, String username, String password, boolean makeAdmin) throws Exception {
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
                .andReturn();

        return result.getResponse().getContentAsString();
    }

    @Test
    void signupValidationAndDuplicateUsername() throws Exception {
        // Invalid input -> 400 with field errors
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jenny123", "username": "aa", "password": "bb"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").exists())
                .andExpect(jsonPath("$.password").exists())
                .andExpect(jsonPath("$.name").exists());

        // Valid signup -> 200
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jenny", "username": "jenny", "password": "password123"}
                                """))
                .andExpect(status().isOk());

        // Duplicate username -> 400 (EntityExistsException)
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jenny", "username": "jenny", "password": "password123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Error: Username is already taken!"));
    }

    @Test
    void loginFailuresAndJwtErrors() throws Exception {
        signupAndLogin("Jenny", "jenny", "password123", false);

        // Wrong password -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "jenny", "password": "wrongpassword"}
                                """))
                .andExpect(status().isUnauthorized());

        // Wrong username -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "unknown", "password": "password123"}
                                """))
                .andExpect(status().isUnauthorized());

        // No token -> 401
        mockMvc.perform(get("/api/restaurants"))
                .andExpect(status().isUnauthorized());

        // Malformed JWT -> 401 handled via GlobalExceptionHandler
        mockMvc.perform(get("/api/restaurants")
                        .header("Authorization", "Bearer not-a-valid-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("Invalid JWT token")));
    }

    @Test
    void rbacRestaurantCrudValidationAndLogging() throws Exception {
        String userToken = signupAndLogin("Jenny", "jenny", "password123", false);
        String adminToken = signupAndLogin("Boss", "boss", "supersecret", true);

        // USER can GET restaurants
        mockMvc.perform(get("/api/restaurants")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(0));

        // USER cannot POST restaurant -> 403
        mockMvc.perform(post("/api/restaurants")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 5.0, "location": "Bangkhen"}
                                """))
                .andExpect(status().isForbidden());

        // ADMIN invalid rating -> 400
        mockMvc.perform(post("/api/restaurants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 6.0, "location": "Bangkhen"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.rating").exists());

        // ADMIN valid POST -> 200
        MvcResult createResult = mockMvc.perform(post("/api/restaurants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 5.0, "location": "Bangkhen"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Art of Coffee"))
                .andReturn();

        // Duplicate name -> 400
        mockMvc.perform(post("/api/restaurants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Art of Coffee", "rating": 4.5, "location": "Bangkhen"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Restaurant name already exists"));

        // Non-existent ID -> 404
        mockMvc.perform(get("/api/restaurants/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Restaurant not found"));

        // Extract ID and test PUT + DELETE
        String body = createResult.getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(put("/api/restaurants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "name": "Art of Coffee", "rating": 4.8, "location": "KU"}
                                """.formatted(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4.8));

        mockMvc.perform(delete("/api/restaurants/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Verify log file was created and contains role login logs
        Path logFile = Path.of("log/restaurant-api.log");
        assertTrue(Files.exists(logFile), "Log file should exist");
        String logContent = Files.readString(logFile);
        assertTrue(logContent.contains("ROLE_USER"), "Log should record ROLE_USER on login");
        assertTrue(logContent.contains("ROLE_ADMIN"), "Log should record ROLE_ADMIN on login");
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
}
