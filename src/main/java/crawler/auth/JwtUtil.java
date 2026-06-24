package crawler.auth;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

import java.time.Instant;


public class JwtUtil {

    private static final String SECRET = "meowmeowmeow";
    private static final String ROLE_CLAIM = "role";
    private static final long TOKEN_LIFETIME_SECONDS = 3600;

    public String generateToken(String username, Role role) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(SECRET);
            return JWT.create()
                    .withSubject(username)
                    .withClaim(ROLE_CLAIM, role.name())
                    .withExpiresAt(Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS))
                    .sign(algorithm);
        } catch (JWTCreationException e) {
            throw new RuntimeException("Не вдалося створити токен: " + e.getMessage(), e);
        }
    }


    public java.util.Optional<AuthenticatedUser> validateToken(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(SECRET);
            JWTVerifier verifier = JWT.require(algorithm).build();
            DecodedJWT decoded = verifier.verify(token);

            String username = decoded.getSubject();
            String roleStr = decoded.getClaim(ROLE_CLAIM).asString();
            Role role = Role.valueOf(roleStr);

            return java.util.Optional.of(new AuthenticatedUser(username, role));
        } catch (JWTVerificationException | IllegalArgumentException e) {

            return java.util.Optional.empty();
        }
    }


    public record AuthenticatedUser(String username, Role role) {
    }
}
