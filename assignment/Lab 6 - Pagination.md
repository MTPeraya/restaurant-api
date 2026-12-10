**Lab : Pagination**  
Usa Sammapun, Kasetsart University  
\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_\_

In this lab, we will add more security into the Restaurant API

- Pagination

## **I. Pagination**

To prevent a get all method to return too many objects, we add pagination.

1. In the restaurant service, change findAll() method and make it paginated.

| *// . . . import . . .* import org.springframework.data.domain.Page; import org.springframework.data.domain.PageRequest;  @Service public class RestaurantService {     *// . . . code . . .*     ~~public List\<Restaurant\> getAll() {~~        ~~return repository.findAll();~~    ~~}~~     public Page\<Restaurant\> getRestaurantsPage(PageRequest pageRequest) {       return repository.findAll(pageRequest);    }    *// . . . code . . .*  } |
| :---- |

2. In the restaurant controller, change findAll() method and make it paginated.  
   

| *// . . . import . . .* import org.springframework.data.domain.Page; import org.springframework.data.domain.PageRequest; import org.springframework.data.domain.Sort; import org.springframework.util.StringUtils;  @RestController @RequestMapping("/api") public class RestaurantController {     *// . . . code . . .*     ~~@GetMapping("/restaurants")~~    ~~public List\<Restaurant\> getAllRestaurants() {~~       ~~return service.getAll();~~    ~~}~~     @GetMapping("/restaurants")    public Page\<Restaurant\> getAllRestaurants(                               @RequestParam(value \= "offset", required \= false) Integer offset,                               @RequestParam(value \= "pageSize", required \= false) Integer pageSize,                               @RequestParam(value \= "sortBy", required \= false) String sortBy) {       if(null \== offset) offset \= 0;       if(null \== pageSize) pageSize \= 10;       if(StringUtils.*isEmpty*(sortBy)) sortBy \="name";       return service.getRestaurantsPage(PageRequest.*of*(offset, pageSize, Sort.*by*(sortBy)));    }    *// . . . code . . .* } |
| :---- |

3. Add a config package and add the following class to specify pagination for API using DTO.

| package ku.restaurant.config; import org.springframework.context.annotation.Configuration; import org.springframework.data.web.config.EnableSpringDataWebSupport; @Configuration @EnableSpringDataWebSupport(pageSerializationMode \=                 EnableSpringDataWebSupport.PageSerializationMode.*VIA\_DTO* ) public class JacksonConfig { } |
| :---- |

4. Post many restaurants.

5. Get restaurants by pages.

Page 1: You can GET with no parameters or using offset=0  
[http\://localhost:8090/api/restaurants](http://localhost:8090/api/restaurants)   
[http\://localhost:8090/api/restaurants?offset=0\&pageSize=10](http://localhost:8090/api/restaurants?offset=0&pageSize=10) 

Page 2: offset must be 1  
[http\://localhost:8090/api/restaurants?offset=1\&pageSize=10](http://localhost:8090/api/restaurants?offset=1&pageSize=10)

