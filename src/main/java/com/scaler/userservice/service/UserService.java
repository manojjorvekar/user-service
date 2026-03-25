package com.scaler.userservice.service;

import com.scaler.userservice.dtos.SendEmailEventDto;
import com.scaler.userservice.dtos.TokenDto;
import com.scaler.userservice.exceptions.UserAlreadyExistsException;
import com.scaler.userservice.models.Role;
import com.scaler.userservice.models.Token;
import com.scaler.userservice.models.User;
import com.scaler.userservice.repository.TokenRepository;
import com.scaler.userservice.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.MacAlgorithm;
import org.antlr.v4.runtime.misc.Pair;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.util.*;

@Service
public class UserService {
    private UserRepository userRepository;
    private BCryptPasswordEncoder bCryptPasswordEncoder;
    private TokenRepository tokenRepository;
    private final SecretKey secretKey;
    private ObjectMapper objectMapper;

    @Autowired
    public UserService(UserRepository userRepository,
                       BCryptPasswordEncoder bCryptPasswordEncoder,
                       TokenRepository tokenRepository,
                       KafkaTemplate<String,String> kafkaTemplate,
                       ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
        this.tokenRepository = tokenRepository;
        this.objectMapper = objectMapper;

//        // Initialize the key ONCE when the service starts
        MacAlgorithm algorithm = Jwts.SIG.HS256;
        secretKey = algorithm.key().build();

    }
    public  Pair<User, MultiValueMap<String,String>> login(String email, String password) {
        Optional<User> opUser = userRepository.findByEmail(email);
        if(opUser.isEmpty()){
            new UserAlreadyExistsException("User with email "+email+" dose not exists");
            return null;
        }
        if(!bCryptPasswordEncoder.matches(password, opUser.get().getHashedPassword())){
            return null;
        }
        User user = opUser.get();

        Role role = new Role();
        role.setName("ADMIN");
        List<Role> roleList = new ArrayList<>();
        roleList.add(role);
        user.setRoles(roleList);

//
//        LocalDate today = LocalDate.now();
//        LocalDate thirtyDaysLater = today.plus(30, ChronoUnit.DAYS);
//
//        // Convert LocalDate to Date
//        Date expiryDate = Date.from(thirtyDaysLater.atStartOfDay(ZoneId.systemDefault()).toInstant());
//
//        Token token = new Token();
//        token.setUser(user);
//        token.setExpiryAt(expiryDate);
//        token.setValue(RandomStringUtils.randomAlphanumeric(128));
//
//        return tokenRepository.save(token);

        Map<String,Object> claims =new HashMap<>();
        claims.put("user_id__",user.getId());
        //claims.put("user_email",user.getEmail());
        claims.put("roles",user.getRoles());
        long timeInMillis = System.currentTimeMillis();
        System.out.println("token creation - current time in millis "+timeInMillis);
        claims.put("iat",timeInMillis);
        long sixHoursInMillis = 6 * 60 * 60 * 1000L;
        claims.put("exp",timeInMillis + sixHoursInMillis);
        System.out.println("token creation - expiry time in millis "+claims.get("exp") + "and calculated" + (timeInMillis - sixHoursInMillis));



        String tokenValue = Jwts.builder().claims(claims).signWith(secretKey).compact();

        MultiValueMap<String,String> headers = new LinkedMultiValueMap<>();
        headers.add(HttpHeaders.SET_COOKIE,tokenValue);
        Pair<User, MultiValueMap<String,String>> response = new Pair<>(user,headers);

        Token token = new Token();
        token.setUser(user);
        token.setExpiryAt(new Date((Long) claims.get("exp")));
        token.setValue(tokenValue);
        tokenRepository.save(token);

        return response;


    }

    public User signup(String name, String email, String password) throws UserAlreadyExistsException {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setHashedPassword(bCryptPasswordEncoder.encode(password));
        user.setEmailVarified(false);

        User user1 = userRepository.save(user);

        System.out.println("user created successfully, setting up dto");
        SendEmailEventDto sendEmailEventDto = new SendEmailEventDto();
        sendEmailEventDto.setTo(email);
        sendEmailEventDto.setFrom("manojjorvekar@gmail.com");
        sendEmailEventDto.setSubject("Welcome to My Application");
        sendEmailEventDto.setBody("Thank you for using my Applicatoion, we are glad to have you on board!");

        return user1 ;
    }

    public ResponseEntity<Void> logout(Token token) {
        Optional<Token> tknOptional = tokenRepository.findByValueAndDeletedEquals(token.getValue(),false);
        if(tknOptional.isEmpty()){
            return ResponseEntity.badRequest().build();
        }
        Token tkn = tknOptional.get();
        tkn.setDeleted(true);
        tokenRepository.save(tkn);
        return ResponseEntity.ok().build();
    }

    public TokenDto validateToken(String tokenValue) {

        JwtParser jwtParser = Jwts.parser().verifyWith(secretKey).build();
        Claims claims = jwtParser.parseSignedClaims(tokenValue).getPayload();

        long expiry = ((Number) claims.get("exp")).longValue();


        System.out.println("token expiry time in millis "+expiry);
        System.out.println("current time in millis "+System.currentTimeMillis());

        if(System.currentTimeMillis() > expiry){
            System.out.println("token has expired");
            return null;
        }

        TokenDto tokenDto = new TokenDto();

// 1. Safe extraction of user_id__ (prevents Integer vs Long crash)
        if (claims.get("user_id__") != null) {
            tokenDto.setUser_id__(((Number) claims.get("user_id__")).longValue());
        }

// 2. Safe extraction of roles using the Mapper
        ObjectMapper mapper = new ObjectMapper();
        Object rolesObject = claims.get("roles");
        if (rolesObject != null) {
            List<Role> roles = mapper.convertValue(
                    rolesObject,
                    new TypeReference<List<Role>>() {}
            );
            tokenDto.setRoles(roles);
        }

// 3. Safe extraction of exp and iat (prevents the crash at lines 180+)
        if (claims.get("exp") != null) {
            tokenDto.setExp(((Number) claims.get("exp")).longValue());
        }

        if (claims.get("iat") != null) {
            tokenDto.setIat(((Number) claims.get("iat")).longValue());
        }

        return tokenDto;


    }
}
