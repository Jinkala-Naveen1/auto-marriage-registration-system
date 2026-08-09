package com.automarriage.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcUserRepository implements UserRepository {
  private static final String FIND_BY_MOBILE =
      "select id, mobile_number, role from users where mobile_number = ?";
  private static final String FIND_BY_ID =
      "select id, mobile_number, role from users where id = ?";
  private static final String CREATE_CITIZEN =
      "insert into users (id, mobile_number, role) values (?, ?, 'CITIZEN') "
          + "on conflict (mobile_number) do update set mobile_number = excluded.mobile_number "
          + "returning id, mobile_number, role";
  private static final String CREATE_REGISTRAR =
      "insert into users (id, mobile_number, role) values (?, ?, 'REGISTRAR') "
          + "on conflict (mobile_number) do update set mobile_number = excluded.mobile_number "
          + "returning id, mobile_number, role";

  private final JdbcTemplate jdbc;

  public JdbcUserRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public UserRecord findOrCreateCitizen(String mobileNumber) {
    return create(CREATE_CITIZEN, mobileNumber);
  }

  @Override
  public Optional<UserRecord> findByMobileNumber(String mobileNumber) {
    return find(FIND_BY_MOBILE, mobileNumber);
  }

  @Override
  public Optional<UserRecord> findById(UUID id) {
    return find(FIND_BY_ID, id);
  }

  @Override
  public UserRecord seedRegistrar(String mobileNumber) {
    var user = create(CREATE_REGISTRAR, mobileNumber);
    if (!"REGISTRAR".equals(user.role())) {
      throw new IllegalStateException("User already has role " + user.role());
    }
    return user;
  }

  private UserRecord create(String sql, String mobileNumber) {
    return jdbc.queryForObject(sql, (rs, rowNum) -> user(rs.getObject("id", UUID.class),
        rs.getString("mobile_number"), rs.getString("role")), UUID.randomUUID(), mobileNumber);
  }

  private Optional<UserRecord> find(String sql, Object value) {
    return jdbc.query(sql, (rs, rowNum) -> user(rs.getObject("id", UUID.class),
        rs.getString("mobile_number"), rs.getString("role")), value).stream().findFirst();
  }

  private static UserRecord user(UUID id, String mobileNumber, String role) {
    return new UserRecord(id, mobileNumber, role);
  }
}
