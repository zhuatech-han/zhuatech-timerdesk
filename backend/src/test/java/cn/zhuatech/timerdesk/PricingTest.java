package cn.zhuatech.timerdesk;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import org.junit.jupiter.api.Test;

class PricingTest {
  final String wk = "00:00=30,12:00=36,18:00=48", we = "00:00=60";

  Pricing interval(String start, int seconds, int covered) {
    var p = new Pricing();
    var t = LocalDateTime.parse(start);
    p.add(t, t.plusSeconds(seconds), wk, we, covered, "A");
    return p;
  }

  @Test
  void evening() {
    assertEquals(4200, interval("2026-12-31T17:30", 3600, 0).charge(0, 0));
  }

  @Test
  void fridayMidnight() {
    var p = interval("2027-01-01T23:30", 3600, 0);
    assertEquals(5400, p.charge(0, 0));
    assertEquals(2, p.lines.size());
  }

  @Test
  void sundayMidnight() {
    assertEquals(4500, interval("2027-01-03T23:30", 3600, 0).charge(0, 0));
  }

  @Test
  void packageExpiry() {
    assertEquals(9500, interval("2027-01-01T23:30", 3600, 2700).charge(8000, 0));
  }

  @Test
  void minimum() {
    assertEquals(5000, interval("2027-01-01T00:00", 1, 0).charge(0, 5000));
  }

  @Test
  void roundingOnce() {
    var p = interval("2027-01-01T17:59:59", 2, 0);
    assertEquals(2, p.charge(0, 0));
  }

  @Test
  void rejectsInvalid() {
    for (String s :
        new String[] {
          "12:00=20",
          "00:00=20,00:00=10",
          "00:00=-2",
          "00:00=1,24:00=4",
          "00:00=0,03:00=1,06:00=2,09:00=4"
        }) assertThrows(Problem.class, () -> Pricing.parse(s));
  }

  @Test
  void modes() {
    assertEquals(1000, Pricing.rounded(1499, "抹至五元"));
    assertEquals(1500, Pricing.rounded(1450, "四舍五入"));
    assertEquals(1400, Pricing.rounded(1450, "舍零取整"));
    assertEquals(1500, Pricing.rounded(1401, "向上取整"));
    assertEquals(1000, Pricing.rounded(1999, "抹至十元"));
  }
}
