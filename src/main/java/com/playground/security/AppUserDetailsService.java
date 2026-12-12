package com.playground.security;

import com.playground.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Lets users sign in with either their username or their email. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String login) {
        return users.findByUsernameIgnoreCase(login)
                .or(() -> users.findByEmailIgnoreCase(login))
                .map(AppUserPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
    }
}
