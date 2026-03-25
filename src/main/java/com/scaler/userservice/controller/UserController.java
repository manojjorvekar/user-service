package com.scaler.userservice.controller;

import com.scaler.userservice.dtos.LoginRequestDto;
import com.scaler.userservice.dtos.LogoutRequestDto;
import com.scaler.userservice.dtos.SignupRequestDto;
import com.scaler.userservice.dtos.TokenDto;
import com.scaler.userservice.models.Token;
import com.scaler.userservice.models.User;
import com.scaler.userservice.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.antlr.v4.runtime.misc.Pair;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "User APIs", description = "Operations related to users")
public class UserController {
    private UserService userService;

    public UserController(UserService userService){
        this.userService = userService;
    }

    @PostMapping("/login")
    @Operation(summary = "Login user and return user details along with auth token")
    public Pair<User, MultiValueMap<String,String>> login(@RequestBody LoginRequestDto request){
        return userService.login(request.getEmail(), request.getPassword());
    }

    @PostMapping("/signup")
    @Operation(summary = "Signup new user")
    public ResponseEntity<?> signUp(@RequestBody SignupRequestDto request){
        try {
            if(request == null || request.getName() == null || request.getEmail() == null || request.getPassword() == null) {
                return ResponseEntity.badRequest().body("Name, email, and password are required");
            }
            User user = userService.signup(request.getName(), request.getEmail(), request.getPassword());
            return ResponseEntity.ok(user);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error during signup: " + e.getMessage());
        }
    }

    @PostMapping("/validate/{tokenValue}")
    @Operation(summary = "Validate auth token and return associated user details if valid")
    public TokenDto validateToken(@PathVariable() String tokenValue){
        return userService.validateToken(tokenValue);
    }

    @GetMapping("/welcome")
    @Operation(summary = "Welcome endpoint to test service availability")
    public String welcomePage(){
        return "Welcome to the User Service!";
    }
}
