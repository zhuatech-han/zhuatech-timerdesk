package cn.zhuatech.timerdesk;

import static cn.zhuatech.timerdesk.Rules.*;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Book {
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;

  Book(JdbcTemplate db, BCryptPasswordEncoder encoder) {
    this.db = db;
    this.encoder = encoder;
  }

  void audit(String actor, String op, String target, String result) {
    db.update(
        "insert into audit(actor,event,target,result,created) values(?,?,?,?,?)",
        actor,
        op,
        target,
        result,
        now());
  }

  Map<String, Object> one(String sql, Object... args) {
    var list = db.queryForList(sql, args);
    if (list.isEmpty()) throw new Problem(404, "记录不存在，请刷新");
    return list.getFirst();
  }

  long scalar(String sql, Object... args) {
    Long v = db.queryForObject(sql, Long.class, args);
    return v == null ? 0 : v;
  }

  int insert(String sql, Object... args) {
    db.update(sql, args);
    return (int) scalar("select last_insert_id()");
  }

  User active(User u, boolean lock) {
    if (lock) scalar("select id from policy where id=1 for update");
    if (u == null
        || scalar(
                "select count(*) from account where id=? and enabled=1 and revision=?",
                u.id(),
                u.revision())
            == 0) throw new Problem(401, "请重新登录");
    return u;
  }

  static long n(Map<String, Object> r, String k) {
    return ((Number) r.get(k)).longValue();
  }

  static String str(Map<String, Object> r, String k) {
    return Objects.toString(r.get(k), "");
  }

  static void check(boolean ok, String why) {
    if (!ok) throw new Problem(409, why);
  }

  static String opt(Map<String, String> d, String k, int len) {
    return Objects.toString(d.get(k), "").isBlank() ? "" : field(d, k, len);
  }

  static int number(Map<String, String> d, String k) {
    String v = field(d, k, 7);
    if (!v.matches("[0-9]{1,7}")) throw new Problem("请填写不超过七位的非负整数");
    return Integer.parseInt(v);
  }

  static final Set<String> OPS =
      Set.of(
          "桌台", "门店", "商品", "进货", "退货", "报损", "盘点", "调拨", "签收", "会员", "充值", "发券", "兑换", "开台", "暂停",
          "继续", "续时", "换台", "并台", "加购", "挂单", "结账", "回款", "退单", "出餐", "退菜", "员工", "停用", "启用", "改密",
          "营销");

  void scope(User u, String shop) {
    u.require(u.admin() || u.dept().equals(shop));
    check(scalar("select count(*) from shop where store=?", shop) == 1, "门店不存在");
  }

  void version(Map<String, Object> r, Map<String, String> d) {
    check(n(r, "revision") == id(d, "revision"), "记录已变化，请刷新");
  }

  @Transactional
  public Object command(User u, Map<String, String> d) {
    active(u, true);
    String op = field(d, "op", 12);
    if (!OPS.contains(op)) throw new Problem("无效操作");
    db.update("insert into submission values(?,?,?)", field(d, "token", 80), u.login(), now());
    int key = opt(d, "id", 9).isEmpty() ? 0 : id(d, "id");
    switch (op) {
      case "桌台" -> {
        u.require(u.admin());
        String store = field(d, "store", 40),
            zone = field(d, "zone", 32),
            title = field(d, "title", 40),
            wk = field(d, "weekday", 100),
            we = field(d, "weekend", 100);
        scope(u, store);
        Pricing.parse(wk);
        Pricing.parse(we);
        long min = money(d.get("minimum")), fee = money(d.get("packagefee"));
        int minutes = number(d, "minutes");
        check(minutes <= 1440 && (minutes > 0 || fee == 0), "包时需在一天内，未包时请将包价设为零");
        if (key == 0)
          key =
              insert(
                  "insert into seat(store,zone,title,weekday,weekend,minimum,minutes,packagefee) values(?,?,?,?,?,?,?,?)",
                  store,
                  zone,
                  title,
                  wk,
                  we,
                  min,
                  minutes,
                  fee);
        else {
          version(one("select * from seat where id=?", key), d);
          check(
              scalar("select count(*) from bill where seat=? and closed is null", key) == 0,
              "使用中的桌台不能修改");
          db.update(
              "update seat set store=?,zone=?,title=?,weekday=?,weekend=?,minimum=?,minutes=?,packagefee=?,revision=revision+1 where id=?",
              store,
              zone,
              title,
              wk,
              we,
              min,
              minutes,
              fee,
              key);
        }
      }
      case "门店" -> {
        u.require(u.admin());
        key = insert("insert into shop(store) values(?)", field(d, "store", 40));
      }
      case "改密" -> {
        check(
            encoder.matches(
                field(d, "old", 72),
                one("select passhash from account where id=?", u.id()).get("passhash").toString()),
            "原密码错误");
        db.update(
            "update account set passhash=?,revision=revision+1 where id=?",
            encoder.encode(password(d.get("password"))),
            u.id());
        key = u.id();
      }
      case "员工" -> {
        u.require(u.admin());
        var store = field(d, "store", 40);
        scope(u, store);
        String role = field(d, "kind", 12), login = field(d, "login", 32);
        check(login.matches("[A-Za-z0-9_-]+"), "账号请用字母数字、短横线或下划线");
        var rights =
            switch (role) {
              case "店长" -> "前台,收银,厨房,仓库,报表,退款";
              case "收银员" -> "前台,收银";
              case "服务员" -> "前台";
              case "厨师" -> "厨房";
              case "库管" -> "仓库";
              case "财务" -> "报表";
              default -> throw new Problem("角色不正确");
            };
        key =
            insert(
                "insert into account(login,label,kind,dept,rights_list,passhash,created) values(?,?,?,?,?,?,?)",
                login,
                field(d, "label", 48),
                role,
                store,
                rights,
                encoder.encode(password(d.get("password"))),
                now());
      }
      case "停用", "启用" -> {
        u.require(u.admin());
        check(
            db.update(
                    "update account set enabled=?,revision=revision+1 where id=? and kind!='admin' and revision=?",
                    op.equals("启用") ? 1 : 0,
                    key,
                    id(d, "revision"))
                == 1,
            "不能变更此账号");
      }
      case "营销" -> {
        u.require(u.admin());
        var mode = field(d, "rounding", 12);
        Pricing.rounded(0, mode);
        long threshold = money(d.get("threshold")), saving = money(d.get("saving"));
        check(saving <= threshold, "减免超过门槛");
        check(
            db.update(
                    "update policy set rounding=?,threshold=?,saving=?,revision=revision+1 where id=1 and revision=?",
                    mode,
                    threshold,
                    saving,
                    id(d, "revision"))
                == 1,
            "规则已变更");
      }
      case "会员" -> {
        u.need("收银");
        int percent = id(d, "discount");
        check(percent <= 100, "折扣不能超过 100%");
        key =
            insert(
                "insert into member(card,person,tier,discount) values(?,?,?,?)",
                field(d, "card", 32),
                field(d, "person", 32),
                field(d, "tier", 20),
                percent);
      }
      case "充值", "发券", "兑换" -> {
        u.need("收银");
        var m = one("select * from member where id=?", key);
        String store = field(d, "store", 40);
        scope(u, store);
        if (op.equals("充值")) {
          long amount = money(d.get("amount"));
          check(amount > 0, "充值不能为零");
          ledger(u, store, null, key, op, "现金", amount, amount, 0);
        } else if (op.equals("发券")) {
          long saving = money(d.get("saving"));
          check(saving > 0, "券额不能为零");
          db.update(
              "insert into coupon(customer,threshold,saving,expiry) values(?,?,?,?)",
              key,
              money(d.get("threshold")),
              saving,
              expiry(d));
        } else {
          var s = stock(store, d);
          long gift = n(s, "gift");
          check(gift > 0, "此商品不参与兑换");
          move(u.login(), s, -1, "兑换", null, null, null);
          ledger(u, store, null, key, op + "#" + s.get("item"), "积分", 0, 0, -gift);
        }
      }
      case "商品" -> {
        u.require(u.admin());
        long price = money(d.get("price")), vip = money(d.get("vip"));
        check(vip <= price, "会员价高于零售价");
        var values =
            new ArrayList<Object>(
                List.of(
                    field(d, "title", 50),
                    field(d, "barcode", 40),
                    field(d, "category", 32),
                    field(d, "kitchen", 32),
                    field(d, "supplier", 40),
                    price,
                    vip,
                    money(d.get("cost")),
                    number(d, "safety"),
                    field(d, "reward", 8),
                    number(d, "gift")));
        if (key == 0)
          key =
              insert(
                  "insert into item(title,barcode,category,kitchen,supplier,price,vip,cost,safety,reward,gift) values(?,?,?,?,?,?,?,?,?,?,?)",
                  values.toArray());
        else {
          values.add(key);
          values.add(id(d, "revision"));
          check(
              db.update(
                      "update item set title=?,barcode=?,category=?,kitchen=?,supplier=?,price=?,vip=?,cost=?,safety=?,reward=?,gift=?,revision=revision+1 where id=? and revision=?",
                      values.toArray())
                  == 1,
              "商品已变更");
        }
      }
      case "进货", "盘点", "退货", "调拨", "报损" -> {
        u.need("仓库");
        var store = field(d, "store", 40);
        scope(u, store);
        var s = stock(store, d);
        int qty = number(d, "qty");
        check(qty <= 100000 && (qty > 0 || op.equals("盘点")), "请检查数量，上限十万");
        String dest = null;
        LocalDate exp = null;
        if (op.equals("盘点")) {
          version(s, d);
          qty -= (int) n(s, "qty");
        } else if (op.equals("进货")) {
          exp = expiry(d);
          check(n(s, "qty") == 0 || exp.toString().equals(str(s, "expiry")), "现有库存到期日不同，请分条码进货");
        } else {
          qty = -qty;
          if (op.equals("调拨")) {
            dest = field(d, "dest", 40);
            check(
                !store.equals(dest) && scalar("select count(*) from shop where store=?", dest) > 0,
                "请选择其他门店");
            op = "在途";
          }
        }
        key = move(u.login(), s, qty, op, null, dest, exp);
      }
      case "签收" -> {
        u.need("仓库");
        var r = one("select * from movement where id=?", key);
        String dest = str(r, "dest");
        scope(u, dest);
        check("在途".equals(r.get("state")), "此单不可签收");
        var s =
            stock(
                dest,
                Map.of(
                    "barcode",
                    str(one("select barcode from item where id=?", r.get("item")), "barcode")));
        check(n(s, "qty") == 0 || str(r, "expiry").equals(str(s, "expiry")), "在库到期日不同");
        move(u.login(), s, -(int) n(r, "delta"), op, null, null, LocalDate.parse(str(r, "expiry")));
        db.update("update movement set state='调拨' where id=?", key);
      }
      case "开台" -> {
        u.need("前台");
        var s = seat(u, key);
        version(s, d);
        idle(key);
        String card = opt(d, "card", 32);
        Object member = null;
        if (!card.isEmpty()) {
          u.need("收银");
          member = one("select id from member where card=?", card).get("id");
        }
        int plan = number(d, "plan");
        check(plan <= 10080, "提醒时间超过七天");
        boolean pack = "包时".equals(d.get("mode"));
        check(!pack || n(s, "minutes") > 0, "桌台未配置包时");
        var t = now();
        key =
            insert(
                "insert into bill(seat,store,title,customer,actor,created,state,accesskey,plan,covered,packagefee,minimum) values(?,?,?,?,?,?,'计时中',?,?,?,?,?)",
                key,
                s.get("store"),
                s.get("title"),
                member,
                u.login(),
                t,
                uuid(),
                plan == 0 && pack ? s.get("minutes") : plan,
                pack ? s.get("minutes") : 0,
                pack ? s.get("packagefee") : 0,
                s.get("minimum"));
        begin(key, s, t);
        touch(s.get("id"));
      }
      case "出餐", "退菜" -> {
        u.need(op.equals("出餐") ? "厨房" : "收银");
        var line =
            one(
                "select d.*,b.store,b.closed from dish d join bill b on d.bill=b.id where d.id=?",
                key);
        scope(u, str(line, "store"));
        check("待出餐".equals(line.get("state")), "已处理");
        if (op.equals("退菜")) {
          check(line.get("closed") == null, "已结账");
          reverseDish(line, u);
          bump(line.get("bill"));
        } else db.update("update dish set state='已出餐' where id=?", key);
      }
      default -> operate(u, d, key, op);
    }
    audit(u.login(), op, "#" + key, "成功");
    return Map.of("id", key);
  }

  static String uuid() {
    return UUID.randomUUID().toString();
  }

  static LocalDate expiry(Map<String, String> d) {
    try {
      var t = LocalDate.parse(field(d, "expiry", 10));
      check(!t.isBefore(now().toLocalDate()), "到期日不能早于今天");
      return t;
    } catch (DateTimeException ex) {
      throw new Problem("请检查日期");
    }
  }

  Map<String, Object> stock(String store, Map<String, String> d) {
    String code = field(d, "barcode", 40);
    var i = one("select id from item where barcode=?", code);
    db.update(
        "insert into stock(store,item) values(?,?) on duplicate key update item=item",
        store,
        i.get("id"));
    return one(
        "select s.*,i.gift,i.title,i.price,i.vip,i.cost,i.kitchen,i.reward from stock s join item i on s.item=i.id where store=? and barcode=?",
        store,
        code);
  }

  int move(
      String actor,
      Map<String, Object> s,
      int delta,
      String state,
      Object bill,
      String dest,
      LocalDate expiry) {
    long remain = n(s, "qty") + delta;
    check(remain >= 0 && remain <= 10000000, "库存不足或超出上限");
    String exp = expiry == null ? str(s, "expiry") : expiry.toString();
    if (remain > 0) check(!exp.isEmpty(), "请先登记进货");
    if (Set.of("销售", "兑换", "在途").contains(state))
      check(!LocalDate.parse(exp).isBefore(now().toLocalDate()), "商品已过期");
    db.update(
        "update stock set qty=?,expiry=?,revision=revision+1 where id=?",
        remain,
        exp.isEmpty() ? null : exp,
        s.get("id"));
    return insert(
        "insert into movement(store,item,delta,remain,actor,created,state,bill,dest,expiry) values(?,?,?,?,?,?,?,?,?,?)",
        s.get("store"),
        s.get("item"),
        delta,
        remain,
        actor,
        now(),
        state,
        bill,
        dest,
        exp.isEmpty() ? null : exp);
  }

  void ledger(
      User u,
      String store,
      Object bill,
      Object customer,
      String event,
      String method,
      long amount,
      long wallet,
      long points) {
    if (customer != null && (wallet != 0 || points != 0))
      check(
          db.update(
                  "update member set balance=balance+?,points=points+? where id=? and balance+?>=0 and points+?>=0",
                  wallet,
                  points,
                  customer,
                  wallet,
                  points)
              == 1,
          "储值余额或可用积分不足");
    db.update(
        "insert into ledger(store,bill,customer,actor,state,method,amount,wallet,score,created) values(?,?,?,?,?,?,?,?,?,?)",
        store,
        bill,
        customer,
        u.login(),
        event,
        method,
        amount,
        wallet,
        points,
        now());
  }

  Map<String, Object> seat(User u, int key) {
    var s = one("select * from seat where id=?", key);
    scope(u, str(s, "store"));
    return s;
  }

  void idle(int seat) {
    check(scalar("select count(*) from bill where seat=? and closed is null", seat) == 0, "桌台已占用");
  }

  void begin(int key, Map<String, Object> s, LocalDateTime t) {
    db.update(
        "insert into spanlog(bill,title,weekday,weekend,began) values(?,?,?,?,?)",
        key,
        s.get("title"),
        s.get("weekday"),
        s.get("weekend"),
        t);
  }

  void touch(Object seat) {
    db.update("update seat set revision=revision+1 where id=?", seat);
  }

  void bump(Object id) {
    db.update("update bill set revision=revision+1 where id=?", id);
  }

  void stop(int key, LocalDateTime t) {
    db.update("update spanlog set ended=? where bill=? and ended is null", t, key);
  }

  void reverseDish(Map<String, Object> line, User u) {
    var s = one("select * from stock where id=?", line.get("stock"));
    check(str(s, "expiry").equals(str(line, "expiry")), "库存已换批，不能自动退回");
    move(u.login(), s, (int) n(line, "qty"), "退菜", line.get("bill"), null, null);
    db.update("update dish set state='已退菜' where id=?", line.get("id"));
  }

  void add(Map<String, Object> r, String actor, Map<String, String> d) {
    check("计时中".equals(r.get("state")), "当前不可点单");
    var s = stock(str(r, "store"), d);
    int qty = id(d, "qty");
    check(qty <= 99, "单次最多 99 件");
    move(actor, s, -qty, "销售", r.get("id"), null, null);
    db.update(
        "insert into dish(bill,stock,title,qty,price,cost,kitchen,actor,created,state,reward,seatname,expiry) values(?,?,?,?,?,?,?,?,?,'待出餐',?,?,?)",
        r.get("id"),
        s.get("id"),
        s.get("title"),
        qty,
        s.get(r.get("customer") == null ? "price" : "vip"),
        s.get("cost"),
        s.get("kitchen"),
        actor,
        now(),
        s.get("reward"),
        r.get("title"),
        s.get("expiry"));
  }

  @Transactional
  public Object guest(Map<String, String> d) {
    scalar("select id from policy where id=1 for update");
    var r = one("select * from bill where accesskey=? and closed is null", field(d, "key", 36));
    if (d.containsKey("barcode")) {
      db.update("insert into submission values(?,'顾客',?)", field(d, "token", 80), now());
      add(r, "顾客", d);
      bump(r.get("id"));
      audit("顾客", "加购", "#" + r.get("id"), "成功");
    }
    return Map.of(
        "title",
        r.get("title"),
        "state",
        r.get("state"),
        "store",
        r.get("store"),
        "menu",
        db.queryForList(
            "select i.title,i.category,i.barcode,i."
                + (r.get("customer") == null ? "price" : "vip")
                + " price,s.qty from stock s join item i on s.item=i.id where s.store=? and s.qty>0 and s.expiry>=? order by category,title",
            r.get("store"),
            now().toLocalDate()),
        "orders",
        db.queryForList(
            "select title,qty,state,price from dish where bill=? order by id desc", r.get("id")));
  }

  Map<String, Object> bill(int id) {
    return one(
        "select b.*,m.card,m.discount from bill b left join member m on m.id=b.customer where b.id=?",
        id);
  }

  void quote(Map<String, Object> r, LocalDateTime t) {
    int key = (int) n(r, "id");
    var p = new Pricing();
    var spans =
        Api.localize(db.queryForList("select * from spanlog where bill=? order by id", key));
    for (var s : spans)
      p.add(
          (LocalDateTime) s.get("began"),
          s.get("ended") == null ? t : (LocalDateTime) s.get("ended"),
          str(s, "weekday"),
          str(s, "weekend"),
          n(r, "covered") * 60,
          str(s, "title"));
    r.put("elapsed", p.seconds);
    r.put("lines", p.lines);
    if (n(r, "plan") > 0) r.put("remaining", n(r, "plan") * 60 - p.seconds);
    var list =
        db.queryForList(
            "select title,qty,price,kitchen,state from dish where bill=? order by id", key);
    r.put("items", list);
    if (r.get("closed") != null) return;
    long charge = p.charge(n(r, "packagefee"), n(r, "minimum")) + n(r, "merged");
    long goods = scalar("select sum(qty*price) from dish where bill=? and state!='已退菜'", key);
    long cost = scalar("select sum(qty*cost) from dish where bill=? and state!='已退菜'", key);
    var policy = one("select * from policy");
    long subtotal = charge + goods;
    long total = r.get("customer") == null ? subtotal : (subtotal * n(r, "discount") + 50) / 100;
    if (total >= n(policy, "threshold")) total -= n(policy, "saving");
    var coupons =
        db.queryForList(
            "select * from coupon where customer=? and usedby is null and expiry>=? and threshold<=? and saving<=? order by saving desc,expiry,id limit 1",
            r.get("customer"),
            t.toLocalDate(),
            total,
            total);
    if (!coupons.isEmpty()) {
      total -= n(coupons.getFirst(), "saving");
      r.put("coupon", coupons.getFirst().get("id"));
    }
    total = Pricing.rounded(total, str(policy, "rounding"));
    r.put("charge", charge);
    r.put("goods", goods);
    r.put("costsum", cost);
    r.put("total", total);
    r.put("rebate", subtotal - total);
  }

  void operate(User u, Map<String, String> d, int key, String op) {
    u.need(
        switch (op) {
          case "退单" -> "退款";
          case "结账", "回款", "并台", "挂单" -> "收银";
          default -> "前台";
        });
    var r = bill(key);
    String store = str(r, "store");
    scope(u, store);
    version(r, d);
    var t = now();
    var customer = r.get("customer");
    var state = str(r, "state");
    boolean running = "计时中".equals(state);
    if (op.equals("回款") || op.equals("退单")) {
      boolean debt = "赊账".equals(state);
      check(debt || state.equals("已结账") && op.equals("退单"), "账单状态已变更");
      if (op.equals("回款")) {
        ledger(u, store, key, customer, op, "现金", n(r, "total"), 0, 0);
        db.update("update bill set state='已结账',paid=?,method='现金' where id=?", t, key);
      } else {
        var reason = field(d, "remark", 160);
        long total = n(r, "total");
        String method = str(r, "method");
        ledger(
            u,
            store,
            key,
            customer,
            op,
            method,
            debt ? 0 : -total,
            method.equals("储值") ? total : 0,
            n(r, "points") - n(r, "earned"));
        for (var line : db.queryForList("select * from dish where bill=? and state!='已退菜'", key))
          reverseDish(line, u);
        db.update("update coupon set usedby=null where usedby=?", key);
        db.update("update bill set state='已退单',remark=? where id=?", reason, key);
      }
      bump(key);
      return;
    }
    check(r.get("closed") == null, "账单已结束");
    bump(key);
    switch (op) {
      case "加购" -> add(r, u.login(), d);
      case "暂停", "挂单" -> {
        check(running || op.equals("挂单") && state.equals("已暂停"), "此状态无法操作");
        stop(key, t);
        db.update("update bill set state=? where id=?", op.equals("暂停") ? "已暂停" : "已挂单", key);
      }
      case "继续" -> {
        check(!running, "已在计时");
        begin(key, seat(u, (int) n(r, "seat")), t);
        db.update("update bill set state='计时中' where id=?", key);
      }
      case "续时" -> {
        int more = id(d, "more");
        check(more <= 1440, "最多续时一天");
        quote(r, t);
        db.update(
            "update bill set plan=? where id=?",
            Math.max(n(r, "plan"), (n(r, "elapsed") + 59) / 60) + more,
            key);
      }
      case "换台", "并台" -> {
        int target = id(d, "target");
        var s = seat(u, target);
        check(target != n(r, "seat") && store.equals(s.get("store")), "请选本店其他桌台");
        stop(key, t);
        touch(r.get("seat"));
        touch(target);
        if (op.equals("换台")) {
          idle(target);
          db.update(
              "update bill set seat=?,title=?,accesskey=? where id=?",
              target,
              s.get("title"),
              uuid(),
              key);
          if (running) begin(key, s, t);
        } else {
          var other = one("select * from bill where seat=? and closed is null", target);
          check(Objects.equals(customer, other.get("customer")), "并台必须属于相同会员或均为散客");
          quote(r, t);
          db.update(
              "update bill set merged=merged+?,revision=revision+1 where id=?",
              r.get("charge"),
              other.get("id"));
          db.update("update dish set bill=? where bill=?", other.get("id"), key);
          db.update(
              "update bill set closed=?,state='已并台',charge=?,joint=?,accesskey=null where id=?",
              t,
              r.get("charge"),
              other.get("id"),
              key);
        }
      }
      case "结账" -> {
        check(!running, "请先暂停或挂单，核对金额");
        quote(r, t);
        int points = number(d, "points");
        String method = field(d, "method", 12);
        boolean debt = method.equals("赊账"), wallet = method.equals("储值");
        check(wallet || debt || method.equals("现金"), "收款方式无效");
        check(customer != null || (!wallet && !debt && points == 0), "请开台时绑定会员");
        long total = n(r, "total") - points;
        check(total >= 0 && (!debt || total > 0), "积分超出应收或欠款为零");
        check(Long.toString(total).equals(d.get("expected")), "金额已变动，请重新核对");
        if (customer != null)
          check(scalar("select points from member where id=?", customer) >= points, "可用积分不足");
        long excluded =
            scalar(
                "select sum(price*qty) from dish where bill=? and state!='已退菜' and reward!='是'",
                key);
        long earned = customer == null ? 0 : Math.max(0, total - excluded) / 100;
        ledger(
            u,
            store,
            key,
            customer,
            debt ? "赊账" : "结账",
            method,
            debt ? 0 : total,
            wallet ? -total : 0,
            earned - points);
        if (r.get("coupon") != null)
          db.update("update coupon set usedby=? where id=?", key, r.get("coupon"));
        db.update(
            "update bill set closed=?,paid=?,state=?,charge=?,goods=?,costsum=?,total=?,rebate=?,points=?,earned=?,coupon=?,cashier=?,method=?,accesskey=null where id=?",
            t,
            debt ? null : t,
            debt ? "赊账" : "已结账",
            r.get("charge"),
            r.get("goods"),
            r.get("costsum"),
            total,
            r.get("rebate"),
            points,
            earned,
            r.get("coupon"),
            u.login(),
            method,
            key);
        touch(r.get("seat"));
      }
      default -> throw new Problem("无效操作");
    }
  }
}
