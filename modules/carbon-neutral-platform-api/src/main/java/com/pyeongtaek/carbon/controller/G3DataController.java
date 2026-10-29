package com.pyeongtaek.carbon.controller;
import com.pyeongtaek.carbon.service.G3DataService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/g3/devices")
@RequiredArgsConstructor
public class G3DataController {
    private final G3DataService data;
    @GetMapping("/{id}/latest")
    public Map<String,Object> latest(@PathVariable String id){return data.latest(id);}
}
