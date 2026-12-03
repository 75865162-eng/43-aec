package com.aec.auth.client.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
@EnableAutoConfiguration
@Controller
public class RedirectController {
	
	@RequestMapping("/")
	String showLoginAction(HttpServletRequest request,HttpServletResponse response, Model model) {
			return "open1688";  
	}
 
}
