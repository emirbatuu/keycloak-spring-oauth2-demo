package com.authtake.demo_api;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello(@AuthenticationPrincipal Jwt jwt) {
        String username = jwt.getClaimAsString("preferred_username");
        return "Merhaba, " + username + "! Token doğru.";
    }

    @GetMapping("/admin")
    public String admin(@AuthenticationPrincipal Jwt jwt) {
        String username = jwt.getClaimAsString("preferred_username");
        return "Merhaba " + username + ", adminsin.";
    }

    @GetMapping("/profile")
    public Map<String, String> profile(@AuthenticationPrincipal Jwt jwt) {
        Map<String, String> info = new HashMap<>();
        info.put("username", jwt.getClaimAsString("preferred_username"));
        info.put("email", jwt.getClaimAsString("email"));
        info.put("name", jwt.getClaimAsString("name"));
        return info;
    }
}