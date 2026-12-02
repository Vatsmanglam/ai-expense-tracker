package com.expenseai.tracker.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards React SPA client-side routes to index.html while leaving /api and static assets untouched.
 */
@Controller
public class SpaForwardController {

    @GetMapping({
        "/login",
        "/register",
        "/dashboard",
        "/expenses",
        "/budgets",
        "/bills",
        "/ai-assistant"
    })
    public String forwardSpaRoutes() {
        return "forward:/index.html";
    }
}
