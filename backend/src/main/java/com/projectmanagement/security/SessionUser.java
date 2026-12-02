package com.projectmanagement.security;
import com.projectmanagement.entity.Account;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
public class SessionUser extends User {
 public final long accountId,version;
 public SessionUser(Account account){
    super(account.username,account.passwordHash,account.enabled,true,true,true,List.of(new SimpleGrantedAuthority("ROLE_"+account.role)));
    accountId=account.id;version=account.securityVersion;
 }
}
