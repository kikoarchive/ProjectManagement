package com.projectmanagement.security;
import com.projectmanagement.repository.Accounts;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.core.userdetails.*;
@Configuration
public class SecurityConfig {
 @Bean BCryptPasswordEncoder passwords(){return new BCryptPasswordEncoder();}
 @Bean UserDetailsService details(Accounts accounts){return name->{
    var a=accounts.findByUsername(name).orElseThrow(()->new UsernameNotFoundException("Обліковий запис відсутній"));
    return new SessionUser(a);
 };}
 @Bean SecurityFilterChain chain(HttpSecurity http)throws Exception{
    return http.authorizeHttpRequests(a->a.requestMatchers("/api/csrf","/error").permitAll().anyRequest().authenticated())
      .formLogin(f->f.loginProcessingUrl("/api/login").successHandler((q,r,a)->r.setStatus(204)).failureHandler((q,r,e)->r.setStatus(401)).permitAll())
      .logout(l->l.logoutUrl("/api/logout").logoutSuccessHandler((q,r,a)->r.setStatus(204)))
      .exceptionHandling(e->e.authenticationEntryPoint((q,r,x)->r.setStatus(401)).accessDeniedHandler((q,r,x)->r.setStatus(403))).build();
 }
}
