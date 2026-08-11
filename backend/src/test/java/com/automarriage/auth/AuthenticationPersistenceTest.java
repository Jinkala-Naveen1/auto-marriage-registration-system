package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.Application;
import com.automarriage.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class AuthenticationPersistenceTest extends PostgresIntegrationTest {
  @Autowired AuthenticationService authentication;
  @Autowired AuthProperties properties;
  @Autowired CredentialHasher hasher;
  @Autowired OtpChallengeService challenges;
  @Autowired JdbcTemplate jdbc;
  @Value("${spring.datasource.url}") String datasourceUrl;
  @Value("${spring.datasource.username}") String datasourceUsername;
  @Value("${spring.datasource.password}") String datasourcePassword;

  @Test
  void mobileSessionCreatedInOneContextResolvesInAnotherContext() {
    clearAuthenticationData();
    String credential = mobileLogin("9876543212");

    try (var second = startContext()) {
      assertThat(second.getBean(AuthenticationService.class).resolve(credential).mobileNumber())
          .isEqualTo("9876543212");
    }
  }

  private ConfigurableApplicationContext startContext() {
    return new SpringApplicationBuilder(Application.class)
        .web(WebApplicationType.NONE)
        .run(
            "--spring.datasource.url=" + datasourceUrl,
            "--spring.datasource.username=" + datasourceUsername,
            "--spring.datasource.password=" + datasourcePassword);
  }

  private String mobileLogin(String mobileNumber) {
    var challenge = challenges.issue(
        mobileNumber,
        ClientType.MOBILE,
        RequestSourceKey.fromTrustedInput("persistence-test:" + mobileNumber, hasher, properties));
    return authentication.verify(challenge.challengeRef(), "123456")
        .sessionCredential();
  }

  private void clearAuthenticationData() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }
}
