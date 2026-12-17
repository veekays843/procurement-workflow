package io.github.veekays843.procurement.infrastructure.security;

import io.github.veekays843.procurement.infrastructure.tenancy.TenantScope;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.UUID;

/**
 * Loads a user at sign-in. The organisation is not known until the user is found, so this
 * one lookup runs with row-level security bypassed; every other query is tenant-scoped.
 */
@Component
class AppUserDetailsService implements UserDetailsService {

    /** A user plus the organisation the access token will be issued for. */
    static final class AppUser extends User {
        final UUID organizationId;

        AppUser(String username, String passwordHash, UUID organizationId, String[] roles) {
            super(username, passwordHash,
                    Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList());
            this.organizationId = organizationId;
        }
    }

    private final JdbcTemplate jdbc;

    AppUserDetailsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        try {
            return TenantScope.bypassing(() -> jdbc.queryForObject(
                    "select username, password_hash, organization_id, roles from users where username = ?",
                    (rs, row) -> new AppUser(rs.getString(1), rs.getString(2), rs.getObject(3, UUID.class),
                            (String[]) rs.getArray(4).getArray()),
                    username));
        } catch (EmptyResultDataAccessException e) {
            throw new UsernameNotFoundException("Unknown user");
        }
    }
}
