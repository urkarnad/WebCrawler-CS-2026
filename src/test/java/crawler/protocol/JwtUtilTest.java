package crawler.protocol;

import crawler.auth.JwtUtil;
import crawler.auth.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private final JwtUtil jwtUtil = new JwtUtil();

    @Test
    void generateThenValidate_returnsCorrectUsernameAndRole() {
        String token = jwtUtil.generateToken("darya", Role.ADMIN);

        var result = jwtUtil.validateToken(token);

        assertTrue(result.isPresent());
        assertEquals("darya", result.get().username());
        assertEquals(Role.ADMIN, result.get().role());
    }

    @Test
    void validateToken_rejectsGarbageString() {
        var result = jwtUtil.validateToken("not.a.valid.jwt");
        assertTrue(result.isEmpty());
    }

    @Test
    void validateToken_rejectsTamperedToken() {
        String token = jwtUtil.generateToken("darya", Role.USER);
        String tampered = token.substring(0, token.length() - 1) + (token.endsWith("a") ? "b" : "a");

        var result = jwtUtil.validateToken(tampered);

        assertTrue(result.isEmpty());
    }

//    @Test
//    void generateToken_differentRolesProduceDifferentClaims() {
//        String userToken = jwtUtil.generateToken("alice", Role.USER);
//        String workerToken = jwtUtil.generateToken("alice", Role.WORKER);
//
//        var userResult = jwtUtil.validateToken(userToken);
//        var workerResult = jwtUtil.validateToken(workerToken);
//
//        assertEquals(Role.USER, userResult.get().role());
//        assertEquals(Role.WORKER, workerResult.get().role());
//    }
}
