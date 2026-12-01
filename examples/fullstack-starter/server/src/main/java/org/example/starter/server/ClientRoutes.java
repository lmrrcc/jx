package org.example.starter.server;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Only declared UI routes fall back to the SPA. API/asset failures retain their status. */
@Controller
public final class ClientRoutes {
    @GetMapping({"/", "/api-demo"})
    public String application() { return "forward:/index.html"; }
}
