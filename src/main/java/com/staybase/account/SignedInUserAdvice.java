package com.staybase.account;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Lets every page show the right navigation. Null when nobody is logged in. */
@ControllerAdvice
public class SignedInUserAdvice {

    @ModelAttribute("signedIn")
    public SignedInUser signedIn(@AuthenticationPrincipal SignedInUser user) {
        return user;
    }
}
