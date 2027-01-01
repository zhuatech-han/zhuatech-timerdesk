[中文](README.md) | [English](README.en.md)

# TimerDesk · 知华桌台计时收银系统

[知华科技 · 上海如静知华信息科技有限公司](https://www.zhuatech.cn/) · v1.0.0 · Spring Boot 4 / Vue 3 / MySQL 8.4

前台按桌台开单，分段累计实际使用时间。顾客扫码追加饮品和简餐，厨房分单出餐，收银员核对台费、商品与优惠后结账。适用于台球厅、包间和按时收费的运动场地。

**商业授权或深度定制开发请联系知华科技** · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993) · WeChat zhuatech / zhuatech2

[部署与操作手册](docs/operations.md) · [License](LICENSE)

## 本地启动

准备 Node.js 24.19+、Docker 和 Compose v2。前端为 Vue 3、Wind 和 NGINX，后端采用 Java 21、Spring Boot 4、Flyway 及 MySQL 8.4。

```sh
npm ci --ignore-scripts
npm run verify
node scripts/init-env.js
docker compose -p timerdesk up -d --build --wait --wait-timeout 240
```

在 <http://127.0.0.1:4430> 用 admin 和本地 .env 中的 ADMIN_PASSWORD 登录。点右上角账号改密。手机点单需部署到手机可访问的 HTTPS 地址。

1. 先建门店、账号和桌台。平日与周末各设一至三段时价，可设最低台费和包时。按北京时间跨日切价，按秒累加后取整到分。
2. 开台后可暂停、继续、延长提醒、换台、并台或挂单。前台加购与扫码点单共用商品库存。每次追加自动生成厨单，按厨口查询和出餐。
3. 暂停后核对会员价、折扣、满减、自动抵券及积分。支持现金登记、储值、赊账、回款和整单退单。财务可查门店毛利、员工和商品排行，按条件导出 XLSX。

单后端多门店，按角色与门店授权，共享商品与会员。使用内部账本、浏览器打印和可选语音。未接外部支付、微信、外部消息、发票及自动打印驱动。相机、打印和语音需在实际设备上验证。

## 实测界面

<img src="docs/images/desk1440.png" width="930" alt="桌台收银">

<img src="docs/images/bills1440.png" width="930" alt="消费账单">

<img src="docs/images/kitchen1440.png" width="930" alt="分厨出餐">


<img src="docs/images/desk390.png" width="245" alt="手机桌台">

<img src="docs/images/guest390.png" width="245" alt="顾客点单">

<img src="docs/images/pay390.png" width="245" alt="手机结账">

<img src="docs/images/members1440.png" width="930" alt="会员资料">

<img src="docs/images/coupons1440.png" width="930" alt="优惠券">

<img src="docs/images/items1440.png" width="930" alt="商品档案">

<img src="docs/images/stock1440.png" width="930" alt="库存预警">

<img src="docs/images/moves1440.png" width="930" alt="库存记录">

<img src="docs/images/ledger1440.png" width="930" alt="收银流水">

<img src="docs/images/daily1440.png" width="930" alt="当日核对">

<img src="docs/images/sales1440.png" width="930" alt="销售明细">

<img src="docs/images/staff1440.png" width="930" alt="员工业绩">

<img src="docs/images/profit1440.png" width="930" alt="商品毛利">

<img src="docs/images/stores1440.png" width="930" alt="门店毛利">

<img src="docs/images/audit1440.png" width="930" alt="审计">

## 回归测试仅限一次性空库

```sh
npx playwright install chromium
WEB_PORT=18902 node scripts/init-env.js .env.qa
docker compose -p timerqa --env-file .env.qa up -d --build --wait --wait-timeout 240
TIMER_ENV=.env.qa CHANNEL=chromium npm test
docker compose -p timerqa --env-file .env.qa stop
```

## 授权与联系

[问题反馈](https://github.com/zhuatech-han/zhuatech-timerdesk/issues)请附版本、复现步骤和脱敏截图。贡献代码请附回归测试。安全问题请私下联系 [han@zhuatech.cn](mailto:han@zhuatech.cn)。

源码公开、非商业使用。软件按现状提供，使用条件及免责声明见 [LICENSE](LICENSE)，第三方版权与许可见 [Wind 资源说明](vendor/README.md)。界面设计流程参考 [unslop](https://github.com/heydamir/unslop)，Damir Sokolovsky（@heydamir），[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。

本系统由知华科技（上海如静知华信息科技有限公司）提供公开源码学习版本，主要用于个人学习、技术研究与非商业交流。未经书面授权不得商用。企业信息化建设、中小企业数字化转型、中小企业 AI 转型、私有化部署、软件外包、软件项目外包、软件实施、FDE 外包、OPC 技术支持及深度定制开发，请访问知华科技官网 <https://www.zhuatech.cn/>，或添加微信 zhuatech、zhuatech2 咨询。

**商业授权或深度定制开发请联系知华科技**

| 微信 zhuatech | 微信 zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="微信 zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="微信 zhuatech2"> |
