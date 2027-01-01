package cn.zhuatech.timerdesk;

import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class TimerDesk {
  public static void main(String[] args) {
    SpringApplication.run(TimerDesk.class, args);
  }

  @Bean
  BCryptPasswordEncoder encoder() {
    return new BCryptPasswordEncoder(11);
  }

  @Bean
  SecurityFilterChain security(HttpSecurity http) throws Exception {
    // All mutations require the non-simple X-TimerDesk header. No cross-origin access.
    return http.csrf(c -> c.disable())
        .logout(c -> c.disable())
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/api/**", "/actuator/health", "/error")
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .build();
  }

  @Bean
  CommandLineRunner bootstrap(
      JdbcTemplate db,
      BCryptPasswordEncoder encoder,
      @Value("${timerdesk.initial}") String password) {
    return args -> {
      if (db.queryForObject("select count(*) from account where kind='admin'", Integer.class)
          == 0) {
        Rules.password(password);
        db.update(
            "insert into account(login,label,passhash,kind,created) values('admin','系统管理员',?,'admin',?)",
            encoder.encode(password),
            Rules.now());
      }
    };
  }
}

record User(
    int id, String login, String label, String kind, int revision, String dept, String rights)
    implements java.io.Serializable {
  boolean admin() {
    return kind.equals("admin");
  }

  boolean can(String k) {
    return admin() || Arrays.asList(rights.split(",")).contains(k);
  }

  void need(String k) {
    require(can(k));
  }

  void require(boolean allowed) {
    if (!allowed) throw new Problem(403, "没有操作权限");
  }
}

class Problem extends RuntimeException {
  final int status;

  Problem(int status, String text) {
    super(text);
    this.status = status;
  }

  Problem(String text) {
    this(400, text);
  }
}

class Rules {
  static LocalDateTime now() {
    return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
  }

  static String password(String value) {
    if (value == null
        || value.isBlank()
        || value.matches("(?s).*\\p{Cntrl}.*")
        || value.length() < 10
        || value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new Problem("密码至少 10 个字符，最长 72 字节");
    return value;
  }

  static long money(String value) {
    if (value == null || !value.matches("(0|[1-9][0-9]{0,5})(\\.[0-9]{1,2})?"))
      throw new Problem("金额应小于 100 万元，最多两位小数");
    long n = new java.math.BigDecimal(value).movePointRight(2).longValueExact();

    return n;
  }

  static String field(Map<String, String> data, String key, int max) {
    String v = data.get(key);
    if (v == null || v.isBlank() || v.strip().length() > max || v.matches("(?s).*\\p{Cntrl}.*"))
      throw new Problem("请检查必填项和字段长度");
    return v.strip();
  }

  static int id(Map<String, String> data, String key) {
    String v = field(data, key, 9);
    if (!v.matches("[1-9][0-9]{0,8}")) throw new Problem("编号或数量应为正整数");
    return Integer.parseInt(v);
  }
}
