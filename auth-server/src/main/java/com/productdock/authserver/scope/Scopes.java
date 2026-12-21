package com.productdock.authserver.scope;

import java.util.Set;

public final class Scopes {

    public static final String SCHEDULE_READ = "schedule:read";
    public static final String FEEDBACK_WRITE = "feedback:write";
    public static final String ADMIN_MODERATE = "admin:moderate";

    public static final Set<String> RESOURCE = Set.of(SCHEDULE_READ, FEEDBACK_WRITE, ADMIN_MODERATE);

    public static final Set<String> OIDC = Set.of("openid", "profile");

    private Scopes() {
    }
}
