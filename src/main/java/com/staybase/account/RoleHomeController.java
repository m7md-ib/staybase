package com.staybase.account;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Landing page that M4 replaces with the guest's bookings. */
@Controller
public class RoleHomeController {

    @GetMapping("/bookings")
    public String bookings() {
        return "bookings/list";
    }
}
