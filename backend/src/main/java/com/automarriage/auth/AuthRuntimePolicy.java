package com.automarriage.auth;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/** Enforces the deployment boundary around intentionally insecure local authentication modes. */
@Component
final class AuthRuntimePolicy implements InitializingBean {
  private final Environment environment;
  private final AuthProperties properties;

  AuthRuntimePolicy(Environment environment, AuthProperties properties) {
    this.environment = environment;
    this.properties = properties;
  }

  @Override
  public void afterPropertiesSet() {
    validate(environment, properties);
  }

  static void validate(Environment environment, AuthProperties properties) {
    boolean explicitlyLocalOrTest = environment.acceptsProfiles(Profiles.of("local", "test"));
    if (!explicitlyLocalOrTest
        && (!properties.secureCookies() || properties.developmentOtpEnabled())) {
      throw new IllegalStateException(
          "Insecure authentication settings require an explicit local or test profile");
    }
  }
}
