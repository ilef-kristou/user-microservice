package tn.fst.spring.usermicroservice.controllers;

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

    // Stockage local des users
    private final List<User> userList = new ArrayList<>();

    // --- Appel vers product-microservice via Ribbon ---
    @GetMapping("/products")
    public List<Map<String, Object>> getProductsFromProductService() {
        List<Map<String, Object>> response = restTemplate.getForObject(PRODUCT_SERVICE_BASE_URL, List.class);
        return response;
    }

    // --- GET all users réel avec port ---
    @GetMapping
    public List<User> getAllUsers() {
        List<User> users = userRepository.findAll(); // récupère de la DB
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

    // --- Méthode utilitaire pour ajouter le port à un User ---
    private User copyUserWithPort(User user) {
        User copy = new User();
        copy.setId(user.getId());
        copy.setName(user.getName() + " (port " + serverPort + ")");
        copy.setEmail(user.getEmail());
        return copy;
    }
}
