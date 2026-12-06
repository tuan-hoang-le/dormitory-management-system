package vn.edu.ktx.dms.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import vn.edu.ktx.dms.domain.AccountRole;

import java.util.Collection;
import java.util.List;

public record AccountPrincipal(Long accountId, String username, String passwordHash, String fullName,
                               AccountRole role, boolean active, Long studentId) implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    public boolean isStudent() {
        return role == AccountRole.STUDENT;
    }

    public boolean isAdmin() {
        return role == AccountRole.ADMIN;
    }
}
