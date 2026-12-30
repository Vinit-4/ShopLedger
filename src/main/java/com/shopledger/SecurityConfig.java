package com.shopledger;
import org.springframework.context.annotation.*; import org.springframework.security.config.annotation.web.builders.HttpSecurity; import org.springframework.security.core.userdetails.*; import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.security.web.SecurityFilterChain;
@Configuration class SecurityConfig {
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
 @Bean UserDetailsService userDetailsService(UserRepo users){return username->users.findByUsername(username).map(u->User.withUsername(u.username).password(u.password).roles("OWNER").build()).orElseThrow(()->new UsernameNotFoundException("Unknown user"));}
 @Bean SecurityFilterChain filterChain(HttpSecurity http)throws Exception{return http.csrf(c->c.ignoringRequestMatchers("/api/**")).authorizeHttpRequests(a->a.requestMatchers("/login","/css/**","/error").permitAll().anyRequest().authenticated()).formLogin(f->f.loginPage("/login").defaultSuccessUrl("/",true).permitAll()).httpBasic(b->{}).logout(l->l.logoutSuccessUrl("/login?logout")).build();}
}
