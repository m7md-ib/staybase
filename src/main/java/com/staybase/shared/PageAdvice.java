package com.staybase.shared;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** What the header needs to know about the page being shown. */
@ControllerAdvice
public class PageAdvice {

    @ModelAttribute("path")
    public String path(HttpServletRequest request) {
        return request.getRequestURI();
    }

    /** The same page in the other language, with its search kept. */
    @ModelAttribute("langUrl")
    public String langUrl(HttpServletRequest request) {
        String other = LocaleContextHolder.getLocale().getLanguage().equals("ar") ? "en" : "ar";
        Object failedPage = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        if (failedPage != null) {
            return failedPage + "?lang=" + other;
        }
        var url = ServletUriComponentsBuilder.fromRequest(request)
                .replaceQueryParam("lang", other)
                .build();
        return url.getPath() + "?" + url.getQuery();
    }
}
