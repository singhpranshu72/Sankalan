package com.playground;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** End-to-end over real HTTP: auth, roles, CSRF, MCQ tests and coding judging. */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PortalFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    /** A browser-like client: keeps cookies and sends the CSRF header on writes. */
    class Client {
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER).build();

        Client() throws Exception {
            call("GET", "/api/auth/me", null); // issues the XSRF-TOKEN cookie
        }

        HttpResponse<String> call(String method, String path, String body) throws Exception {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Accept", "application/json");
            if (body != null) b.header("Content-Type", "application/json");
            if (!method.equals("GET")) {
                cookies.getCookieStore().getCookies().stream()
                        .filter(c -> c.getName().equals("XSRF-TOKEN")).map(HttpCookie::getValue).findFirst()
                        .ifPresent(t -> b.header("X-XSRF-TOKEN", t));
            }
            b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        }

        JsonNode ok(String method, String path, String body) throws Exception {
            HttpResponse<String> r = call(method, path, body);
            assertThat(r.statusCode()).as(method + " " + path + " -> " + r.body()).isBetween(200, 299);
            return r.body().isEmpty() ? null : json.readTree(r.body());
        }
    }

    @Test
    void fullFlow() throws Exception {
        // ---- pages require login ----
        Client anon = new Client();
        HttpResponse<String> page = anon.call("GET", "/index.html", null);
        assertThat(page.statusCode()).isEqualTo(302);
        assertThat(page.headers().firstValue("Location").orElse("")).endsWith("/login.html");
        assertThat(anon.call("GET", "/login.html", null).statusCode()).isEqualTo(200);
        assertThat(anon.call("GET", "/api/subjects?type=MCQ", null).statusCode()).isEqualTo(401);

        // ---- POST without CSRF token is rejected ----
        HttpResponse<String> noCsrf = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"login\":\"x\",\"password\":\"y\",\"role\":\"STUDENT\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(noCsrf.statusCode()).isEqualTo(403);

        // ---- admin signup needs the key ----
        Client admin = new Client();
        String adminSignup = """
                {"fullName":"Ada Admin","username":"ada","email":"ada@example.com","password":"secret123","role":"ADMIN","adminKey":"%s"}""";
        assertThat(admin.call("POST", "/api/auth/signup", adminSignup.formatted("wrong")).statusCode()).isEqualTo(403);
        JsonNode me = admin.ok("POST", "/api/auth/signup", adminSignup.formatted("test-admin-key"));
        assertThat(me.get("role").asString()).isEqualTo("ADMIN");
        assertThat(admin.call("GET", "/index.html", null).statusCode()).isEqualTo(200);

        // ---- admin creates MCQ subject + question ----
        long mcqId = admin.ok("POST", "/api/admin/subjects",
                "{\"name\":\"Test MCQ Subject\",\"description\":\"d\",\"type\":\"MCQ\"}").get("id").asLong();
        long qId = admin.ok("POST", "/api/admin/mcq/subjects/" + mcqId + "/questions", """
                {"questionText":"2+2?","options":["3","4","5","6"],"correctOption":1,"explanation":"basic"}""").get("id").asLong();

        // ---- admin creates coding topic + problem (1 sample, 1 hidden test) ----
        long topicId = admin.ok("POST", "/api/admin/subjects",
                "{\"name\":\"Test Topic\",\"type\":\"CODING\"}").get("id").asLong();
        long problemId = admin.ok("POST", "/api/admin/coding/subjects/" + topicId + "/problems", """
                {"title":"Double it","description":"Print 2*N","difficulty":"EASY","testCases":[
                  {"input":"3","expectedOutput":"6","sample":true},
                  {"input":"50","expectedOutput":"100","sample":false}]}""").get("id").asLong();

        // deleting a subject cascades to its questions
        long tmp = admin.ok("POST", "/api/admin/subjects", "{\"name\":\"Temp\",\"type\":\"MCQ\"}").get("id").asLong();
        long tmpQ = admin.ok("POST", "/api/admin/mcq/subjects/" + tmp + "/questions",
                "{\"questionText\":\"q\",\"options\":[\"a\",\"b\",\"c\",\"d\"],\"correctOption\":0}").get("id").asLong();
        admin.ok("DELETE", "/api/admin/subjects/" + tmp, null);
        assertThat(admin.call("GET", "/api/subjects/" + tmp, null).statusCode()).isEqualTo(404);
        assertThat(admin.call("PUT", "/api/admin/mcq/questions/" + tmpQ,
                "{\"questionText\":\"q\",\"options\":[\"a\",\"b\",\"c\",\"d\"],\"correctOption\":0}").statusCode()).isEqualTo(404);

        admin.ok("POST", "/api/auth/logout", null);
        assertThat(admin.call("GET", "/api/subjects?type=MCQ", null).statusCode()).isEqualTo(401);

        // ---- student ----
        Client student = new Client();
        student.ok("POST", "/api/auth/signup", """
                {"fullName":"Sam Student","username":"sam","email":"sam@example.com","password":"secret123","role":"STUDENT"}""");
        // duplicate username rejected
        assertThat(new Client().call("POST", "/api/auth/signup", """
                {"fullName":"Other","username":"SAM","email":"other@example.com","password":"secret123","role":"STUDENT"}""")
                .statusCode()).isEqualTo(400);

        // students can't use admin APIs
        assertThat(student.call("POST", "/api/admin/subjects", "{\"name\":\"Hack\",\"type\":\"MCQ\"}").statusCode()).isEqualTo(403);
        assertThat(student.call("GET", "/api/admin/coding/problems/" + problemId, null).statusCode()).isEqualTo(403);

        // the test view must not leak answers
        HttpResponse<String> testView = student.call("GET", "/api/mcq/subjects/" + mcqId + "/test", null);
        assertThat(testView.body()).contains("2+2?").doesNotContain("correctOption").doesNotContain("basic");

        JsonNode result = student.ok("POST", "/api/mcq/subjects/" + mcqId + "/submit",
                "{\"answers\":{\"" + qId + "\":1},\"timeTakenSeconds\":12}");
        assertThat(result.get("correct").asInt()).isEqualTo(1);
        assertThat(student.ok("GET", "/api/mcq/subjects/" + mcqId + "/attempts", null).size()).isEqualTo(1);
        JsonNode subjectsList = student.ok("GET", "/api/subjects?type=MCQ", null);
        JsonNode mine = null;
        for (JsonNode s : subjectsList) if (s.get("id").asLong() == mcqId) mine = s;
        assertThat(mine.get("bestScore").asLong()).isEqualTo(1);

        // problem view shows only the sample test
        JsonNode problem = student.ok("GET", "/api/coding/problems/" + problemId, null);
        assertThat(problem.get("samples").size()).isEqualTo(1);
        assertThat(problem.toString()).doesNotContain("100");

        // judging: wrong then right
        JsonNode wrong = student.ok("POST", "/api/coding/problems/" + problemId + "/submit",
                "{\"language\":\"python\",\"code\":\"print(int(input())*3)\"}");
        assertThat(wrong.get("verdict").asString()).isEqualTo("WRONG_ANSWER");
        // long code (well beyond 255 chars) must be storable
        String padding = "# padding comment line to make the source long\\n".repeat(200);
        JsonNode right = student.ok("POST", "/api/coding/problems/" + problemId + "/submit",
                "{\"language\":\"python\",\"code\":\"" + padding + "print(int(input())*2)\"}");
        assertThat(right.get("verdict").asString()).isEqualTo("ACCEPTED");
        assertThat(right.get("passed").asInt()).isEqualTo(2);
        // the hidden test's data is not returned
        assertThat(right.get("tests").get(1).get("input").isNull()).isTrue();

        JsonNode ce = student.ok("POST", "/api/coding/problems/" + problemId + "/submit",
                "{\"language\":\"java\",\"code\":\"public class Main { oops }\"}");
        assertThat(ce.get("verdict").asString()).isEqualTo("COMPILATION_ERROR");

        JsonNode list = student.ok("GET", "/api/coding/subjects/" + topicId + "/problems", null);
        assertThat(list.get(0).get("solved").asBoolean()).isTrue();

        // ---- login: wrong tab, wrong password, correct ----
        Client again = new Client();
        HttpResponse<String> wrongTab = again.call("POST", "/api/auth/login",
                "{\"login\":\"sam\",\"password\":\"secret123\",\"role\":\"ADMIN\"}");
        assertThat(wrongTab.statusCode()).isEqualTo(401);
        assertThat(wrongTab.body()).contains("Student login");
        assertThat(again.call("POST", "/api/auth/login",
                "{\"login\":\"sam\",\"password\":\"nope\",\"role\":\"STUDENT\"}").statusCode()).isEqualTo(401);
        again.ok("POST", "/api/auth/login", "{\"login\":\"sam@example.com\",\"password\":\"secret123\",\"role\":\"STUDENT\"}");
        assertThat(again.ok("GET", "/api/auth/me", null).get("username").asString()).isEqualTo("sam");
    }
}
