package cn.zhuatech.timerdesk;

import static cn.zhuatech.timerdesk.Book.*;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
class Queries {
  final Book b;

  final org.springframework.jdbc.core.JdbcTemplate db;

  Queries(Book book, org.springframework.jdbc.core.JdbcTemplate db) {
    this.db = db;
    b = book;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Object page(User u, Map<String, String> d) {
    String kind = fieldKind(d), sql, search;
    boolean shared = false;
    var t = Rules.now();
    String sales =
        "select d.id,b.store,d.bill,d.title,d.qty,d.qty*d.price amount,d.qty*(d.price-d.cost) profit,b.closed created,b.cashier actor from dish d join bill b on b.id=d.bill where b.state in ('已结账','赊账') and d.state!='已退菜'";
    String group = "";
    if (kind.equals("menu")) {
      u.need("前台");
      String store = Rules.field(d, "store", 40);
      b.scope(u, store);
      return Map.of(
          "rows",
          db.queryForList(
              "select i.id,i.title,i.barcode,s.qty from item i join stock s on s.item=i.id where store=? and qty>0 and expiry>=? order by category,title limit 1000",
              store,
              t.toLocalDate()));
    }
    switch (kind) {
      case "seats" -> {
        u.need("前台");
        sql =
            "select s.*,coalesce(b.state,'空闲') state,b.id ticket,b.created,b.plan from seat s left join bill b on s.id=b.seat and b.closed is null";
        search = "title,zone,store";
      }
      case "bills" -> {
        u.need("前台");
        sql = "select * from bill";
        search = "id,title,actor,store";
      }
      case "kitchen" -> {
        u.require(u.can("厨房") || u.can("收银"));
        sql =
            "select d.id,d.bill,d.title,d.seatname,d.kitchen,d.qty,d.actor,d.created,d.state,b.store,b.closed from dish d join bill b on d.bill=b.id";
        search = "kitchen,title,bill,seatname";
      }
      case "members" -> {
        u.need("收银");
        shared = true;
        sql = "select * from member";
        search = "person,card,tier";
      }
      case "coupons" -> {
        u.need("收银");
        shared = true;
        sql =
            "select c.*,m.card,if(usedby is not null,'已核销',if(expiry<'"
                + t.toLocalDate()
                + "','已过期','可用')) state from coupon c join member m on m.id=c.customer";
        search = "card";
      }
      case "items" -> {
        u.need("仓库");
        shared = true;
        sql = "select * from item";
        search = "title,category,supplier,barcode";
      }
      case "stock" -> {
        u.need("仓库");
        sql =
            "select i.title,i.barcode,i.supplier,sh.store,coalesce(s.qty,0) qty,s.expiry,s.revision,i.safety,coalesce(s.id,-(sh.id*1000000+i.id)) id,case when coalesce(s.qty,0)=0 then '低库存' when s.expiry<'"
                + t.toLocalDate()
                + "' then '已过期' when s.expiry<='"
                + t.toLocalDate().plusDays(30)
                + "' then '临期' when coalesce(s.qty,0)<=safety then '低库存' else '正常' end state,greatest(0,i.safety+coalesce((select sum(-delta) from movement where store=sh.store and item=i.id and state in ('销售','退菜') and created>='"
                + t.minusDays(7)
                + "'),0)-coalesce(s.qty,0)) suggested from shop sh cross join item i left join stock s on s.item=i.id and sh.store=s.store";
        search = "title,barcode,store,supplier";
      }
      case "moves" -> {
        u.need("仓库");
        sql = "select m.*,i.title,i.barcode from movement m join item i on m.item=i.id";
        search = "title,barcode,store,actor,dest";
      }
      case "ledger", "daily" -> {
        u.need("报表");
        sql = "select l.*,m.card from ledger l left join member m on m.id=l.customer";
        search = "actor,store,bill,card,method";
        if (kind.equals("daily")) group = "store,method,state";
      }
      case "sales", "revenue", "profit" -> {
        u.need("报表");
        sql = sales;
        search = "store,title,actor,bill";
        if (!kind.equals("sales")) group = "store,title";
      }
      case "stores", "staff", "customers" -> {
        u.need("报表");
        sql =
            "select b.id,b.store,b.cashier actor,b.total amount,b.total-b.costsum profit,b.closed created,m.card from bill b left join member m on m.id=b.customer where b.state in ('已结账','赊账')"
                + (kind.equals("customers") ? " and customer is not null" : "");
        search = "store,actor,card";
        group =
            kind.equals("staff") ? "store,actor" : kind.equals("stores") ? "store" : "store,card";
      }
      case "accounts" -> {
        u.require(u.admin());
        sql =
            "select id,login,label,kind,dept store,revision,if(enabled=1,'启用','停用') state from account";
        search = "login,label,store";
      }
      case "shops" -> {
        u.require(u.admin());
        sql = "select * from shop";
        search = "store";
      }
      case "policy" -> {
        u.require(u.admin());
        sql = "select * from policy";
        search = "rounding";
      }
      case "audit" -> {
        u.require(u.admin());
        sql = "select *,result state from audit";
        search = "event,actor,target";
      }
      default -> throw new Problem("页面不存在");
    }
    String where = " from (" + sql + ") t where 1=1";
    List<Object> args = new ArrayList<>();
    if (!u.admin() && !shared) {
      where += kind.equals("moves") ? " and (store=? or dest=?)" : " and store=?";
      args.add(u.dept());
      if (kind.equals("moves")) args.add(u.dept());
    }
    String q = opt(d, "q", 48), state = opt(d, "state", 16);
    if (!q.isEmpty()) {
      where += " and locate(?,concat_ws(' '," + search + "))>0";
      args.add(q);
    }
    if (!state.isEmpty()
        && Set.of(
                "seats", "bills", "kitchen", "coupons", "stock", "moves", "audit", "ledger",
                "daily")
            .contains(kind)) {
      where += " and state=?";
      args.add(state);
    }
    if (Set.of(
            "sales",
            "revenue",
            "profit",
            "staff",
            "customers",
            "stores",
            "ledger",
            "daily",
            "bills",
            "moves",
            "kitchen",
            "audit")
        .contains(kind)) {
      for (String k : List.of("start", "end"))
        if (!opt(d, k, 10).isEmpty()) {
          try {
            var day = java.time.LocalDate.parse(d.get(k));
            boolean end = k.equals("end");
            where += end ? " and created<?" : " and created>=?";
            args.add(day.plusDays(end ? 1 : 0).atStartOfDay());
          } catch (Exception e) {
            throw new Problem("日期不正确");
          }
        }
    }
    String sort = kind.equals("seats") ? "id" : "id desc";
    if (!group.isEmpty()) {
      where =
          " from (select max(id) id,"
              + group
              + ",count(*) orders,sum(amount) amount"
              + (kind.equals("daily")
                  ? ",sum(wallet) wallet,sum(score) score"
                  : ",sum(profit) profit")
              + (group.contains("title") ? ",sum(qty) qty" : "")
              + where
              + " group by "
              + group
              + ") ranked";
      sort = (kind.equals("profit") ? "profit" : "amount") + " desc,id desc";
    }
    long total = b.scalar("select count(*)" + where, args.toArray());
    long page =
        Math.min(d.containsKey("page") ? Rules.id(d, "page") : 1, Math.max(1, (total + 9) / 10));
    boolean export = "true".equals(d.get("export"));
    if (export) check(total <= 2000 && !kind.equals("seats") && !kind.equals("bills"), "请缩小导出范围");
    var rows =
        Api.localize(
            db.queryForList(
                "select *"
                    + where
                    + " order by "
                    + sort
                    + (export ? " limit 2000" : " limit 10 offset " + (page - 1) * 10),
                args.toArray()));
    for (var row : rows) {
      if (kind.equals("seats")) {
        var rates =
            Pricing.parse(str(row, t.getDayOfWeek().getValue() > 5 ? "weekend" : "weekday"));
        for (var band : rates)
          if (!band.start().isAfter(t.toLocalTime())) row.put("rate", band.cents());
      }
      if (kind.equals("bills") || row.get("ticket") != null) {
        var r = b.bill((int) n(row, kind.equals("bills") ? "id" : "ticket"));
        b.quote(r, t);
        if (!u.can("收银")) {
          for (String field :
              List.of("card", "customer", "discount", "coupon", "points", "earned")) {
            r.remove(field);
            row.remove(field);
          }
        }
        r.remove("costsum");
        row.remove("costsum");
        if (kind.equals("bills")) row.putAll(r);
        else {
          r.remove("revision");
          r.remove("id");

          row.put("billrev", b.scalar("select revision from bill where id=?", row.get("ticket")));
          row.putAll(r);
        }
      }
    }
    return Map.of("rows", Api.localize(rows), "total", total, "page", page);
  }

  String fieldKind(Map<String, String> d) {
    return Rules.field(d, "kind", 24);
  }
}
