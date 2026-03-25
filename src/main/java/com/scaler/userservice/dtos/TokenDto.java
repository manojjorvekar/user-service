package com.scaler.userservice.dtos;
import com.scaler.userservice.models.Role;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class TokenDto {
    private long user_id__;
    private long exp;
    private List<Role> roles;
    private long iat;
}
