package com.example.messengerapplication.service;

import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.UserRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }


    @Override
    public User loadUserByUsername(String username) throws UsernameNotFoundException {
        User user=userRepository.findByUsernameIgnoreCase(username);
        if(user==null){
            System.out.println(user);
            throw new UsernameNotFoundException("Enter valid username");

        }
        return user;
    }
}
