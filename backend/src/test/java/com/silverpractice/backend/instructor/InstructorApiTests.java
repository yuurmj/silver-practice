package com.silverpractice.backend.instructor;

import java.util.List;
import java.util.Map;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:instructor;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
class InstructorApiTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    MockHttpSession teacher;

    @BeforeEach
    void setup() {
        db.update("DELETE FROM review_step");
        db.update("DELETE FROM practice_session");
        db.update("DELETE FROM assignment");
        db.update("DELETE FROM instructor_link");
        db.update("DELETE FROM app_user");
        db.update("INSERT INTO app_user(id,name,role,login_code,pin_hash) VALUES ('teacher','강사','instructor','TEACHER','hash')");
        db.update("INSERT INTO app_user(id,name,role,login_code,pin_hash) VALUES ('other','다른 강사','instructor','OTHER','hash')");
        teacher = new MockHttpSession();
        teacher.setAttribute("userId", "teacher");
    }

    String register(String name) throws Exception {
        var response = mvc.perform(post("/api/v1/instructor/learners").session(teacher)
            .contentType("application/json").content(json.writeValueAsString(Map.of("name",name,"pin","0123"))))
            .andExpect(status().isCreated()).andExpect(jsonPath("loginCode").value(org.hamcrest.Matchers.matchesPattern("[A-Z]{2}[0-9]{4}")))
            .andExpect(jsonPath("pin").doesNotExist()).andReturn();
        return json.readTree(response.getResponse().getContentAsString()).get("id").asText();
    }

    String assign(String id) throws Exception {
        var request = Map.of("scenarioId","cafe", "targets",Map.of("drink","latte","temperature","hot","size","large","place","dine-in"),"learnerIds",List.of(id));
        var response = mvc.perform(post("/api/v1/instructor/assignments").session(teacher)
            .contentType("application/json").content(json.writeValueAsString(request)))
            .andExpect(status().isCreated()).andReturn();
        return json.readTree(response.getResponse().getContentAsString()).get("assignments").get(0).get("id").asText();
    }

    @Test
    void authenticationAndOwnership() throws Exception {
        mvc.perform(get("/api/v1/instructor/learners")).andExpect(status().isUnauthorized());
        String learner = register("김순자");
        var student = new MockHttpSession();
        student.setAttribute("userId",learner);
        mvc.perform(get("/api/v1/instructor/scenarios").session(student)).andExpect(status().isForbidden());
        var other = new MockHttpSession();
        other.setAttribute("userId","other");
        mvc.perform(get("/api/v1/instructor/learners/"+learner+"/results").session(other)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/instructor/learners/"+learner+"/pin").session(other)
            .contentType("application/json").content("{\"pin\":\"1234\"}")).andExpect(status().isNotFound());
    }

    @Test
    void registrationAndPinResetPersistSafely() throws Exception {
        String id = register("김순자");
        String hash = db.queryForObject("SELECT pin_hash FROM app_user WHERE id=?",String.class,id);
        assertTrue(PasswordEncoderFactories.createDelegatingPasswordEncoder().matches("0123",hash));
        db.update("UPDATE app_user SET failed_count=5,locked_until=? WHERE id=?",OffsetDateTime.now().plusMinutes(5),id);
        mvc.perform(put("/api/v1/instructor/learners/"+id+"/pin").session(teacher)
            .contentType("application/json").content("{\"pin\":\"0123\"}")).andExpect(status().isNoContent());
        assertEquals(0, db.queryForObject("SELECT failed_count FROM app_user WHERE id=?",Integer.class,id));
        assertNull(db.queryForObject("SELECT locked_until FROM app_user WHERE id=?",OffsetDateTime.class,id));
        mvc.perform(get("/api/v1/instructor/learners").session(teacher)).andExpect(jsonPath("learners.length()").value(1));
        mvc.perform(post("/api/v1/instructor/learners").session(teacher).contentType("application/json")
            .content("{\"name\":\"\",\"pin\":\"0123\"}")).andExpect(status().isUnprocessableContent());
        assertEquals(3, db.queryForObject("SELECT COUNT(*) FROM app_user",Integer.class));
        mvc.perform(post("/api/v1/instructor/learners").session(teacher).contentType("application/json")
            .content("{\"name\":\"학습자\",\"pin\":1234}")).andExpect(status().isUnprocessableContent());
    }

    @Test
    void invalidAssignmentsAreAtomic() throws Exception {
        String id = register("학습자");
        mvc.perform(post("/api/v1/instructor/assignments").session(teacher).contentType("application/json")
            .content(json.writeValueAsString(Map.of("scenarioId","cafe","targets",Map.of(),"learnerIds",List.of(id)))))
            .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("details.missingStepIds.length()").value(4));
        var input = Map.of("scenarioId","reservation","targets",Map.of("date","dec-4","time","18","people",2),"learnerIds",List.of(id,"other"));
        mvc.perform(post("/api/v1/instructor/assignments").session(teacher).contentType("application/json")
            .content(json.writeValueAsString(input))).andExpect(status().isNotFound());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM assignment",Integer.class));
        String assignment = assign(id);
        mvc.perform(get("/api/v1/instructor/learners/"+id+"/results").session(teacher))
            .andExpect(jsonPath("assignments[0].id").value(assignment))
            .andExpect(jsonPath("assignments[0].sessions").isEmpty());
    }

    @Test
    void resultsAndUnlinkPreserveHistory() throws Exception {
        String id = register("학습자");
        String done = assign(id);
        String pending = assign(id);
        db.update("UPDATE assignment SET status='completed' WHERE id=?",done);
        db.update("INSERT INTO practice_session(id,assignment_id,kind,mode,status,started_at,steps_json) VALUES('original',?,'practice','solo','completed',?,'[]')",done,OffsetDateTime.now().minusMinutes(5));
        db.update("INSERT INTO practice_session(id,assignment_id,kind,mode,status,original_session_id,started_at,steps_json) VALUES('review',?,'review','solo','completed','original',?,'[]')",done,OffsetDateTime.now());
        db.update("INSERT INTO review_step(assignment_id,step_id,label,reasons_json) VALUES(?,'temperature','온도','[{\"kind\":\"errors\",\"count\":2}]')",done);
        mvc.perform(get("/api/v1/instructor/learners/"+id+"/results").session(teacher))
            .andExpect(status().isOk()).andExpect(jsonPath("assignments.length()").value(2));
        var result = mvc.perform(get("/api/v1/instructor/learners/"+id+"/results").session(teacher)).andReturn();
        var assignments = json.readTree(result.getResponse().getContentAsString()).get("assignments");
        for (var item : assignments) {
            if (done.equals(item.get("id").asText())) {
                assertEquals("review",item.get("sessions").get(0).get("kind").asText());
                assertEquals("original",item.get("sessions").get(0).get("originalSessionId").asText());
                assertEquals("practice",item.get("sessions").get(1).get("kind").asText());
                assertEquals(2,item.get("reviewSteps").get(0).get("reasons").get(0).get("count").asInt());
            }
        }
        mvc.perform(delete("/api/v1/instructor/learners/"+id+"/link").session(teacher)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/instructor/learners/"+id+"/link").session(teacher)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/instructor/learners/"+id+"/results").session(teacher)).andExpect(status().isNotFound());
        assertEquals("closed",db.queryForObject("SELECT status FROM assignment WHERE id=?",String.class,pending));
        assertEquals("completed",db.queryForObject("SELECT status FROM assignment WHERE id=?",String.class,done));
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM practice_session",Integer.class));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM app_user WHERE id=?",Integer.class,id));
    }

    @Test
    void validReservationAndDuplicateRecipients() throws Exception {
        String id = register("학습자");
        var input = Map.of("scenarioId","reservation","targets",Map.of("date","dec-4","time","18","people",2),"learnerIds",List.of(id,id));
        mvc.perform(post("/api/v1/instructor/assignments").session(teacher).contentType("application/json")
            .content(json.writeValueAsString(input))).andExpect(status().isCreated())
            .andExpect(jsonPath("assignments.length()").value(1));
        mvc.perform(get("/api/v1/instructor/scenarios").session(teacher))
            .andExpect(status().isOk()).andExpect(jsonPath("scenarios.length()").value(2));
        mvc.perform(get("/api/v1/instructor/learners/"+id+"/results").session(teacher))
            .andExpect(jsonPath("assignments[0].targetLabels[2].valueLabel").value("2명"));
    }

    @Test
    void learnerCodeSkipsAnExistingInstructorCode() throws Exception {
        db.execute("ALTER SEQUENCE learner_code_sequence RESTART WITH 0");
        db.update("UPDATE app_user SET login_code='AA0000' WHERE id='other'");
        String id = register("학습자");
        assertEquals("AA0001",db.queryForObject("SELECT login_code FROM app_user WHERE id=?",String.class,id));
    }
}
