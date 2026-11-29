package com.smartinventory.support;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("test")
public class BoomController {

    @GetMapping("/api/test/boom")
    public void boom() {
        throw new IllegalStateException("SELECT password FROM app_user");
    }
}
