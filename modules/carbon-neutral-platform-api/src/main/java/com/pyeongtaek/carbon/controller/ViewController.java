package com.pyeongtaek.carbon.controller;

import jakarta.servlet.http.HttpServletRequest;import jakarta.servlet.http.HttpServletResponse;import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;import org.springframework.web.bind.annotation.RequestMapping;import org.springframework.web.bind.annotation.RequestMethod;

import java.io.IOException;

@Controller
public class ViewController {

    @RequestMapping(value = {"/main", "/carbon/main"}, method = {RequestMethod.GET, RequestMethod.POST})
    public void main(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendRedirect(request.getContextPath() + "/carbon/index.html");
        return;
    }
}
