package tn.fst.spring.usermicroservice.controllers;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import tn.fst.spring.usermicroservice.entities.User;
import tn.fst.spring.usermicroservice.repositories.UserRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserController {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private UserRepository userRepository;

    @Value("${server.port}")
    private String serverPort;

    private final String PRODUCT_SERVICE_BASE_URL = "http://product-microservice/products";

    private final List<User> userList = new ArrayList<>();

    // --- GET all users réel avec port ---
    @GetMapping
    public List<User> getAllUsers() {
        List<User> users = userRepository.findAll(); 
        List<User> usersWithPort = new ArrayList<>();

        if (users.isEmpty()) {
            User emptyUser = new User();
            emptyUser.setName("No users found (port " + serverPort + ")");
            usersWithPort.add(emptyUser);
        } else {
            for (User u : users) {
                usersWithPort.add(copyUserWithPort(u));
            }
        }
        return usersWithPort;
    }

    @GetMapping("/{id}")
    public ResponseEntity<User> getUserById(@PathVariable Long id) {
        return userList.stream()
                .filter(u -> u.getId().equals(id))
                .findFirst()
                .map(u -> ResponseEntity.ok(copyUserWithPort(u)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/create")
    public User createUser(@RequestBody User user) {
        userList.add(user);
        return copyUserWithPort(user);
    }

    @PutMapping("/{id}")
    public ResponseEntity<User> updateUser(@PathVariable Long id, @RequestBody User user) {
        for (int i = 0; i < userList.size(); i++) {
            if (userList.get(i).getId().equals(id)) {
                userList.set(i, user);
                return ResponseEntity.ok(copyUserWithPort(user));
            }
        }
        return ResponseEntity.notFound().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Long id) {
        boolean removed = userList.removeIf(u -> u.getId().equals(id));
        if (removed) return ResponseEntity.ok("Deleted user " + id + " on port " + serverPort);
        return ResponseEntity.notFound().build();
    }

    // --- Appel vers product-microservice avec Resilience4j ---
    @GetMapping("/products")
    @Retry(name = "myRetry", fallbackMethod = "fallbackGetProducts")
    @RateLimiter(name = "myRateLimiter", fallbackMethod = "fallbackGetProducts")
    @CircuitBreaker(name = "productmicroService", fallbackMethod = "fallbackGetProducts")
    public List<Map<String, Object>> getProductsFromProductService() {
        return restTemplate.getForObject(PRODUCT_SERVICE_BASE_URL, List.class);
    }

    // --- Méthode fallback ---
    public List<Map<String, Object>> fallbackGetProducts(Exception e) {
        List<Map<String, Object>> fallback = new ArrayList<>();
        fallback.add(Map.of("message", "Service produit indisponible, veuillez réessayer plus tard"));
        return fallback;
    }

    // --- Méthode utilitaire pour ajouter le port à un User ---
    private User copyUserWithPort(User user) {
        User copy = new User();
        copy.setId(user.getId());
        copy.setName(user.getName() + " (port " + serverPort + ")");
        copy.setEmail(user.getEmail());
        return copy;
    }
}
