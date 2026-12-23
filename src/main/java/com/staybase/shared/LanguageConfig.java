package com.staybase.shared;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

/** Arabic by default; {@code ?lang=en} or {@code ?lang=ar} switches and is remembered. */
@Configuration
public class LanguageConfig implements WebMvcConfigurer {

    /** Jordan for month names such as كانون الثاني. "nu-latn" keeps digits as 0-9, so prices, dates and room numbers look the same everywhere. */
    private static final Locale ARABIC = Locale.forLanguageTag("ar-JO-u-nu-latn");

    private static final Map<String, Locale> SUPPORTED = Map.of("ar", ARABIC, "en", Locale.ENGLISH);

    @Bean
    public LocaleResolver localeResolver() {
        var resolver = new CookieLocaleResolver("staybase-lang");
        resolver.setDefaultLocale(ARABIC);
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookieHttpOnly(true);
        resolver.setCookieSameSite("Lax");
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        var interceptor = new LocaleChangeInterceptor() {
            @Override
            protected Locale parseLocaleValue(String value) {
                Locale locale = SUPPORTED.get(value);
                if (locale == null) {
                    throw new IllegalArgumentException("Unsupported language");
                }
                return locale;
            }
        };
        interceptor.setParamName("lang");
        interceptor.setIgnoreInvalidLocale(true);
        registry.addInterceptor(interceptor);
    }
}
