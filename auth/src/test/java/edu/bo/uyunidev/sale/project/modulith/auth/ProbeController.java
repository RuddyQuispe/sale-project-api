package edu.bo.uyunidev.sale.project.modulith.auth;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoint outside the public auth paths: it answers the authenticated subject. */
@RestController
class ProbeController {

    @GetMapping("/api/probe")
    ResponseEntity<String> subject(Principal principal) {
        return ResponseEntity.ok(principal.getName());
    }
}
