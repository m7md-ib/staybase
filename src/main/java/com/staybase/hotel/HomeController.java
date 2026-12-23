package com.staybase.hotel;

import com.staybase.reservation.StayForm;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class HomeController {

    private final HotelRepository hotels;

    public HomeController(HotelRepository hotels) {
        this.hotels = hotels;
    }

    @GetMapping("/")
    public String home(@ModelAttribute("form") StayForm form, Model model) {
        model.addAttribute("hotel", hotels.find().orElse(null));
        return "home";
    }
}
