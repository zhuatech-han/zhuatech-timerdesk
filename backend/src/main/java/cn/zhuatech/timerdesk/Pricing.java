package cn.zhuatech.timerdesk;

import static cn.zhuatech.timerdesk.Book.*;
import static cn.zhuatech.timerdesk.Rules.*;

import java.time.*;
import java.util.*;

class Pricing {
  record Band(LocalTime start, long cents) {}

  static List<Band> parse(String value) {
    List<Band> list = new ArrayList<>();
    for (String part : value.split(",", -1)) {
      if (!part.matches("([01][0-9]|2[0-3]):[0-5][0-9]=.+"))
        throw new Problem("时价请用 00:00=30,18:00=48 格式");
      var time = LocalTime.parse(part.substring(0, 5));
      if (list.isEmpty()
          ? !time.equals(LocalTime.MIDNIGHT)
          : !time.isAfter(list.getLast().start()) || list.size() >= 3)
        throw new Problem("从 00:00 起按升序设置一至三段");
      list.add(new Band(time, money(part.substring(6))));
    }
    return list;
  }

  long seconds, weighted;
  final List<String> lines = new ArrayList<>();

  void add(
      LocalDateTime from,
      LocalDateTime to,
      String work,
      String weekend,
      long covered,
      String seat) {
    if (from.isAfter(to)) throw new Problem("时间异常，请核对服务器时钟");
    var normal = parse(work);
    var rest = parse(weekend);
    while (from.isBefore(to)) {
      var bands = from.getDayOfWeek().getValue() >= 6 ? rest : normal;
      var end = from.toLocalDate().plusDays(1).atStartOfDay();
      long rate = 0;
      for (var b : bands) {
        if (b.start().isAfter(from.toLocalTime())) {
          end = from.toLocalDate().atTime(b.start());
          break;
        }
        rate = b.cents();
      }
      if (end.isAfter(to)) end = to;
      long duration = Duration.between(from, end).getSeconds(),
          free = Math.min(duration, Math.max(0, covered - seconds));
      seconds += duration;
      weighted = Math.addExact(weighted, Math.multiplyExact(duration - free, rate));
      lines.add(
          seat
              + "  "
              + from
              + " 至 "
              + end
              + " · "
              + duration
              + " 秒 × ¥"
              + java.math.BigDecimal.valueOf(rate, 2)
              + "/小时"
              + (free > 0 ? " · 包时 " + free + " 秒" : ""));
      from = end;
    }
  }

  long charge(long base, long minimum) {
    return Math.max(minimum, base + (weighted + 1800) / 3600);
  }

  static long rounded(long v, String mode) {
    return switch (mode) {
      case "不抹零" -> v;
      case "舍零取整" -> v / 100 * 100;
      case "向上取整" -> (v + 99) / 100 * 100;
      case "四舍五入" -> (v + 50) / 100 * 100;
      case "抹至五元" -> v / 500 * 500;
      case "抹至十元" -> v / 1000 * 1000;
      default -> throw new Problem("请选择抹零方式");
    };
  }
}
