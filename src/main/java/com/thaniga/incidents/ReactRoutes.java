package com.thaniga.incidents;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Opening or refreshing a page address inside the React app returns the app itself. */
@Controller
public class ReactRoutes {
    @GetMapping({"/new", "/dashboard", "/incidents/{id}"})
    String app() {
        return "forward:/index.html";
    }
}
