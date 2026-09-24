package com.automarriage.draft;

public final class IdentityMasker {
  private static final int VISIBLE_SUFFIX_LENGTH = 4;

  private IdentityMasker() {}

  public static ApplicationDraft mask(ApplicationDraft draft) {
    return new ApplicationDraft(
        draft.schemaVersion(), draft.application(), party(draft.bride()), party(draft.groom()),
        draft.marriage(), draft.witnesses().stream().map(IdentityMasker::witness).toList(),
        draft.progress());
  }

  public static String maskValue(String value) {
    if (value == null) {
      return null;
    }
    if (value.length() <= VISIBLE_SUFFIX_LENGTH) {
      return "*".repeat(value.length());
    }
    String suffix = value.substring(value.length() - VISIBLE_SUFFIX_LENGTH);
    return "*".repeat(value.length() - VISIBLE_SUFFIX_LENGTH) + suffix;
  }

  private static PartyDraft party(PartyDraft party) {
    if (party == null) {
      return null;
    }
    return new PartyDraft(party.legalName(), party.dateOfBirth(), party.mobileNumber(),
        identity(party.identity()), party.address());
  }

  private static WitnessDraft witness(WitnessDraft witness) {
    return new WitnessDraft(witness.id(), witness.legalName(), witness.mobileNumber(),
        identity(witness.identity()), witness.address());
  }

  private static IdentityMetadataDraft identity(IdentityMetadataDraft identity) {
    if (identity == null || identity.value() == null) {
      return identity;
    }
    return new IdentityMetadataDraft(identity.type(), maskValue(identity.value()));
  }
}
