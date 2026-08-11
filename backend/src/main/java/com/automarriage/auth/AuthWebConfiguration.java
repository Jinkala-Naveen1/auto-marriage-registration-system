package com.automarriage.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AuthWebConfiguration implements WebMvcConfigurer {
  private final CsrfInterceptor csrfInterceptor;

  public AuthWebConfiguration(CsrfInterceptor csrfInterceptor) {
    this.csrfInterceptor = csrfInterceptor;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(csrfInterceptor);
  }
}
