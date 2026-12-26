package in.hisab.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import in.hisab.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class AuthTest extends IntegrationTest {
    @Autowired MockMvc mvc;

    @BeforeEach
    void startSignedOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void dataNeedsSignIn() throws Exception {
        mvc.perform(get("/api/entries")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/balances")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/parties")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerNeedsTheInviteCode() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(register("9000000001", "guess")))
                .andExpect(status().isForbidden());
    }

    @Test
    void wrongPasswordIsRefused() throws Exception {
        signUp("9000000002");
        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"9000000002\",\"password\":\"not-the-one\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changesNeedTheCsrfToken() throws Exception {
        MockHttpSession session = signUp("9000000003");
        mvc.perform(post("/api/parties").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sahu Traders\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void oneBusinessCannotSeeAnother() throws Exception {
        MockHttpSession first = signUp("9000000004");
        MockHttpSession second = signUp("9000000005");
        mvc.perform(post("/api/parties").session(first).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sahu Traders\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/parties").session(second))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void passwordCanBeChanged() throws Exception {
        MockHttpSession session = signUp("9000000006");
        mvc.perform(post("/api/auth/password").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-one-1\",\"newPassword\":\"another-pass-2\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/password").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"long-enough-1\",\"newPassword\":\"another-pass-2\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"9000000006\",\"password\":\"another-pass-2\"}"))
                .andExpect(status().isOk());
    }

    private MockHttpSession signUp(String phone) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(register(phone, "dev-invite")))
                .andExpect(status().isCreated())
                .andReturn().getRequest().getSession(false);
    }

    private static String register(String phone, String code) {
        return """
                {"phone":"%s","password":"long-enough-1","name":"Test",
                 "businessName":"Test Store","inviteCode":"%s"}
                """.formatted(phone, code);
    }
}
