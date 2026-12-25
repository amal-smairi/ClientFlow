package com.crm.platform.controller;

import com.crm.platform.service.HomePreferencesService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/platform/home-preferences")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The injected preference service is retained intentionally.")
public class HomePreferencesController {
    private final HomePreferencesService preferences;
    public HomePreferencesController(HomePreferencesService preferences){this.preferences=preferences;}
    @GetMapping public Map<String,Object> current(){return preferences.current();}
    @PutMapping public Map<String,Object> save(@RequestBody Map<String,Object> body){return preferences.save(body);}
}
