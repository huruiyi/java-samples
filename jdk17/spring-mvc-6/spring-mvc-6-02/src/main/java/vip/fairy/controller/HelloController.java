package vip.fairy.controller;

import org.springframework.web.bind.annotation.*;
import vip.fairy.model.Person;

import java.util.Arrays;
import java.util.List;

@RestController
public class HelloController {


  /**
   * <a href="http://localhost:8081/app/">默认地址 / Default endpoint</a>
   * <p>
   * <a href="http://localhost:8081/app/hello">字符串响应 / String response</a>
   */
  //@RequestMapping(value = {"/", "/hello"})
  //@GetMapping(value = "/hello")
  @GetMapping(value =  {"/", "/hello"})
  public String hello() {
    return "hello,你好！！";
  }

  /**
   * <a href="http://localhost:8081/app/person_json">JSON 响应 / JSON response</a>
   */
  @GetMapping(value = "/person_json", produces = "application/json;charset=utf-8")
  public List<Person> personsJson() {
    return Arrays.asList(new Person(1L, "张三", 18, "广州"), new Person(2L, "李四", 20, "上海"), new Person(3L, "王五", 30, "河南"));
  }

  /**
   * <a href="http://localhost:8081/app/person_xml">XML 响应 / XML response</a>
   */
  @GetMapping(value = "/person_xml", produces = "application/xml;charset=utf-8")
  public List<Person> personsXml() {
    return Arrays.asList(new Person(1L, "张三", 18, "广州"), new Person(2L, "李四", 20, "上海"), new Person(3L, "王五", 30, "河南"));
  }

  /**
   * POST http://localhost:8081/app/person，演示 JSON 请求体与 Java 对象之间的转换。
   * POST http://localhost:8081/app/person demonstrates conversion between a JSON body and a Java object.
   */
  @PostMapping(path = "/person", produces = "application/json;charset=utf-8", consumes = "application/json;charset=utf-8")
  public Person add(@RequestBody Person person) {
    System.out.println(person);
    return person;
  }

}
