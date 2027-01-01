export const pages = {
  seats: [
    "桌台收银",
    "前台",
    "title zone state rate elapsed remaining total",
    "桌台",
    "空闲 计时中 已暂停 已挂单",
    "门店收银",
  ],
  bills: [
    "消费账单",
    "前台",
    "title state created actor charge goods total",
    null,
    "计时中 已暂停 已挂单 已结账 赊账 已退单 已并台",
  ],
  kitchen: [
    "分厨出餐",
    "厨房",
    "kitchen seatname title qty state bill created",
    null,
    "待出餐 已出餐 已退菜",
  ],
  members: [
    "会员资料",
    "收银",
    "person card tier discount balance points",
    "会员",
    null,
    "会员与营销",
  ],
  coupons: [
    "优惠券",
    "收银",
    "card threshold saving expiry state usedby",
    null,
    "可用 已核销 已过期",
  ],
  policy: ["结账优惠", "管理", "rounding threshold saving"],
  items: [
    "商品档案",
    "仓库",
    "title barcode category kitchen price vip cost",
    "商品",
    null,
    "商品与库存",
  ],
  stock: [
    "库存预警",
    "仓库",
    "title barcode state qty safety expiry suggested",
    null,
    "低库存 临期 已过期 正常",
  ],
  moves: [
    "库存记录",
    "仓库",
    "title state delta remain dest actor created",
    null,
    "进货 盘点 退货 调拨 在途 签收 报损 兑换 销售 退菜",
  ],
  ledger: [
    "收银流水",
    "报表",
    "state bill method amount wallet score actor created",
    null,
    "结账 退单 赊账 回款 充值",
    "营业报表",
  ],
  daily: ["当日核对", "报表", "store method state orders amount wallet score"],
  sales: ["销售明细", "报表", "title bill qty amount profit actor created"],
  staff: ["员工业绩", "报表", "actor store orders amount profit"],
  customers: ["会员排行", "报表", "card store orders amount profit"],
  revenue: ["商品收入排行", "报表", "title store qty amount profit"],
  profit: ["商品毛利排行", "报表", "title store qty amount profit"],
  stores: ["门店毛利", "报表", "store orders amount profit"],
  shops: ["门店管理", "管理", "store", "门店", null, "系统管理"],
  accounts: ["员工账号", "管理", "label login kind store state", "员工"],
  audit: [
    "操作日志",
    "管理",
    "event actor target state created",
    null,
    "成功 失败 拒绝",
  ],
};
export const forms = {
  桌台: "store zone title weekday weekend minimum minutes packagefee",
  开台: "mode plan card?",
  加购: "barcode qty",
  续时: "more",
  并台: "target",
  换台: "target",
  结账: "method points",
  退单: "remark",
  会员: "card person tier discount",
  发券: "store threshold saving expiry",
  兑换: "store barcode",
  充值: "store amount",
  营销: "threshold saving rounding",
  商品: "title barcode category kitchen supplier price vip cost safety reward gift",
  进货: "store barcode qty expiry",
  退货: "store barcode qty",
  盘点: "store barcode qty",
  调拨: "store barcode qty dest",
  报损: "store barcode qty",
  员工: "login label password store kind",
  门店: "store",
  改密: "old password",
};
export const options = {
  mode: ["计时", "包时"],
  method: ["现金", "储值", "赊账"],
  reward: ["是", "否"],
  kind: ["店长", "收银员", "服务员", "厨师", "库管", "财务"],
  rounding: [
    "不抹零",
    "舍零取整",
    "向上取整",
    "四舍五入",
    "抹至五元",
    "抹至十元",
  ],
};
export const labels = {
  id: "编号",
  store: "门店",
  zone: "区域",
  title: "名称",
  state: "状态",
  weekday: "平日时价",
  weekend: "周末时价",
  minimum: "最低台费",
  minutes: "包时（分钟）",
  packagefee: "包时价",
  created: "时间",
  ticket: "账单号",
  plan: "提醒分钟",
  rate: "当前时价",
  elapsed: "已用时长",
  remaining: "距提醒",
  total: "应收",
  actor: "经办人",
  charge: "台费",
  goods: "商品金额",
  kitchen: "厨口",
  seatname: "下单桌台",
  qty: "数量",
  bill: "账单",
  person: "会员姓名",
  card: "会员卡号",
  tier: "等级",
  discount: "实付比例（%）",
  balance: "储值余额",
  points: "积分",
  threshold: "满额门槛",
  saving: "减免金额",
  expiry: "到期日",
  usedby: "核销单号",
  rounding: "抹零方式",
  barcode: "商品条码",
  category: "分类",
  price: "单价",
  vip: "会员价",
  cost: "成本",
  safety: "预警量",
  suggested: "建议补货",
  delta: "数量变动",
  remain: "结存",
  dest: "接收门店",
  method: "收款方式",
  amount: "金额",
  wallet: "储值变动",
  score: "积分变动",
  orders: "笔数",
  profit: "毛利",
  label: "员工姓名",
  login: "账号",
  kind: "角色",
  event: "操作",
  target: "目标台号 ID",
  mode: "计价方式",
  more: "续时（分钟）",
  remark: "退单原因",
  supplier: "供应商",
  reward: "参与积分",
  gift: "兑换所需积分",
  old: "原密码",
  password: "新密码",
  joint: "并入账单",
  closed: "结束时间",
  paid: "收款时间",
  cashier: "收银员",
  covered: "含时（分钟）",
  merged: "并入台费",
  earned: "新增积分",
  coupon: "核销券号",
  rebate: "优惠合计",
};
export const defaults = {
  store: "中心店",
  weekday: "00:00=30,18:00=48",
  weekend: "00:00=48,18:00=60",
  minimum: "0",
  minutes: 0,
  packagefee: 0,
  mode: "计时",
  method: "现金",
  plan: 0,
  more: 30,
  qty: 1,
  discount: 100,
  points: 0,
  tier: "普通",
  reward: "是",
  gift: 0,
  safety: 5,
  kind: "收银员",
  threshold: 0,
};
export const currency =
    "minimum packagefee rate total charge goods balance threshold saving price vip cost amount wallet profit merged rebate".split(
      " ",
    ),
  numeric = [
    ...currency,
    "minutes",
    "qty",
    "points",
    "score",
    "suggested",
    "orders",
    "delta",
    "remain",
    "safety",
  ];
export const money = (x) => "¥" + (Number(x) / 100).toFixed(2);
export function show(r, k) {
  if (r[k] == null || r[k] === "") return "—";
  if (k === "elapsed" || k === "remaining") {
    let n = Math.abs(r[k]);
    return (
      (k === "remaining" && r[k] <= 0 ? "已到时 +" : "") +
      [Math.floor(n / 3600), Math.floor(n / 60) % 60, n % 60]
        .map((x) => String(x).padStart(2, "0"))
        .join(":")
    );
  }
  if (k === "weekday" || k === "weekend")
    return r[k]
      .split(",")
      .map((x) => x.replace("=", " ¥"))
      .join("　");
  return currency.includes(k)
    ? money(r[k])
    : String(r[k]).replace(/^(\d{4}-\d\d-\d\d)T/, "$1 ");
}
export function actions(k, r, admin, can) {
  if (k === "seats" && !r.ticket) return admin ? ["开台", "桌台"] : ["开台"];
  if (k === "seats" || k === "bills") {
    if (r.closed)
      return [
        r.state === "赊账" && can("收银") && "回款",
        ["赊账", "已结账"].includes(r.state) && can("退款") && "退单",
      ].filter(Boolean);
    const live = r.state === "计时中";
    return [
      live ? "加购" : can("收银") && "结账",
      live ? "暂停" : "继续",
      "续时",
      "换台",
      can("收银") && "并台",
      can("收银") && r.state !== "已挂单" && "挂单",
    ].filter(Boolean);
  }
  if (k === "kitchen" && r.state === "待出餐")
    return [can("厨房") && "出餐", !r.closed && can("收银") && "退菜"].filter(
      Boolean,
    );
  if (k === "stock")
    return r.revision ? ["进货", "盘点", "调拨", "退货", "报损"] : ["进货"];
  return (
    {
      members: ["充值", "发券", "兑换"],
      policy: ["营销"],
      accounts:
        r.kind === "admin" ? [] : [r.state === "启用" ? "停用" : "启用"],
      items: admin ? ["商品"] : [],
      moves: r.state === "在途" ? ["签收"] : [],
    }[k] || []
  );
}
