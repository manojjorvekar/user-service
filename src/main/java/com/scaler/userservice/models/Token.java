package com.scaler.userservice.models;

import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;
@Getter
@Setter
@Entity
public class Token extends BaseModel{

    private String value;
    @ManyToOne
    private User user;
    private Date expiryAt;

    public Token() {

    }
}
