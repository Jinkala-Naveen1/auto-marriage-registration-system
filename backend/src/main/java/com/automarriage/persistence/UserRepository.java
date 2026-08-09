package com.automarriage.persistence;

import java.util.Optional;

public interface UserRepository {
  UserRecord findOrCreateCitizen(String mobileNumber);

  Optional<UserRecord> findById(java.util.UUID id);

  Optional<UserRecord> findByMobileNumber(String mobileNumber);

  UserRecord seedRegistrar(String mobileNumber);
}
