package vip.fairy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import vip.fairy.config.AppConfig;
import vip.fairy.config.RootConfig;
import vip.fairy.admin.AdminConfig;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.SharedGreetingService;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import vip.fairy.model.Person;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@WebAppConfiguration
@ExtendWith(SpringExtension.class)
@ContextHierarchy({
    @ContextConfiguration(name = "root", classes = RootConfig.class),
    @ContextConfiguration(name = "app", classes = AppConfig.class)
})
public class BeansTest {

  @Autowired
  private WebApplicationContext context;

  MockMvc mockMvc;

  @BeforeEach
  void setup(WebApplicationContext wac) {
    this.mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
  }


  @Test
  void test() {
    Person person = context.getBean(Person.class);
    System.out.println(person);
  }

  @Test
  void test2() throws Exception {
    mockMvc.perform(get("/person_json"))
        .andExpect(status().isOk())
        .andExpect(content().contentType("application/json;charset=utf-8"));
  }

  @Test
  void mvcCallableUsesAsyncProcessing() throws Exception {
    MvcResult pending = mockMvc.perform(get("/demo/async")
            .requestAttr(DemoSettings.REQUEST_ID_ATTRIBUTE, "test-request"))
        .andExpect(request().asyncStarted()).andReturn();
    MvcResult completed = mockMvc.perform(asyncDispatch(pending)).andExpect(status().isOk()).andReturn();
    assertTrue(new ObjectMapper().readTree(completed.getResponse().getContentAsString()).get("async").asBoolean());
  }

  @Test
  void databaseRequestsHaveTheirOwnJsonValidationErrors() throws Exception {
    MvcResult malformed = mockMvc.perform(post("/demo/contacts").contentType("application/json").content("{"))
        .andExpect(status().isBadRequest()).andReturn();
    assertEquals("请求格式无效，请使用有效 ID 和 JSON 请求体。",
        new ObjectMapper().readTree(malformed.getResponse().getContentAsString()).get("error").asText());
    mockMvc.perform(get("/demo/contacts/not-a-number"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void mvcContextsShareRootServicesButKeepControllersSeparate() {
    try (AnnotationConfigWebApplicationContext admin = new AnnotationConfigWebApplicationContext()) {
      admin.setParent(context.getParent());
      admin.setServletContext(context.getServletContext());
      admin.register(AdminConfig.class);
      admin.refresh();
      assertSame(context.getBean(SharedGreetingService.class), admin.getBean(SharedGreetingService.class));
      assertFalse(admin.containsLocalBean("helloController"));
      assertFalse(context.containsLocalBean("adminController"));
    }
  }

}
