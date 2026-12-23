package com.staybase.hotel;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final HotelRepository hotels;

    public HomeController(HotelRepository hotels) {
        this.hotels = hotels;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("hotel", hotels.find().orElse(null));
        return "home";
    }
}
