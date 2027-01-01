[中文](README.md) | [English](README.en.md)

# TimerDesk · Timed table billing and checkout

[知华科技 · 上海如静知华信息科技有限公司](https://www.zhuatech.cn/) · v1.0.0 · Spring Boot 4 / Vue 3 / MySQL 8.4

Run a billiard hall, private rooms or courts from the same browser on desktop and mobile. Track occupied time across price bands and midnight, take repeat orders by table link, and reconcile receipts with stock and member balances.

**Licensing and custom development** · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993) · WeChat zhuatech / zhuatech2

[Operations in Chinese](docs/operations.md) · [License](LICENSE)

## Run locally

Use Node.js 24.19+ and Docker Compose v2. The stack includes Vue 3, Wind, NGINX, Spring Boot 4, Java 21, Flyway and MySQL 8.4.

```sh
npm ci --ignore-scripts
npm run verify
node scripts/init-env.js
docker compose -p timerdesk up -d --build --wait --wait-timeout 240
```

Open <http://127.0.0.1:4430> as admin with ADMIN_PASSWORD from the private .env file. Change it from the account menu. Use a reachable HTTPS domain for mobile ordering. UI and operations guide are in Simplified Chinese.

1. Create seats, weekday and weekend rates, a minimum time charge and optional prepaid durations. Charge by the second with a single final rounding in cents. Rates change at midnight in Shanghai time.
2. Start, pause, resume, extend the reminder, transfer or merge tables. Add menu items at the counter or by a per-session QR link. Stock is deducted immediately.
3. Pause before checkout. Verify member prices, discounts, coupons and points. Record cash, stored value, outstanding balances and full reversals. Review sales, margin, employee totals, receipts and stock movement. Export filtered results as XLSX.

A single backend serves multiple shops with a shared catalog and member directory. Staff access is scoped by role and shop. This edition uses internal balances, browser print layouts and optional browser speech. It has no external payments, WeChat integration, automatic printer drivers, invoice issuance or external messaging. Test on your device before relying on capture, speech or printing.

## Screenshots

<img src="docs/images/desk1440.png" width="930" alt="Table desk">

<img src="docs/images/bills1440.png" width="930" alt="Bills">

<img src="docs/images/kitchen1440.png" width="930" alt="Kitchen">


<img src="docs/images/desk390.png" width="245" alt="Mobile desk">

<img src="docs/images/guest390.png" width="245" alt="Guest orders">

<img src="docs/images/pay390.png" width="245" alt="Checkout">

<img src="docs/images/members1440.png" width="930" alt="Members">

<img src="docs/images/coupons1440.png" width="930" alt="Coupons">

<img src="docs/images/items1440.png" width="930" alt="Products">

<img src="docs/images/stock1440.png" width="930" alt="Stock">

<img src="docs/images/moves1440.png" width="930" alt="Movements">

<img src="docs/images/ledger1440.png" width="930" alt="Ledger">

<img src="docs/images/daily1440.png" width="930" alt="Daily reconciliation">

<img src="docs/images/sales1440.png" width="930" alt="Sales">

<img src="docs/images/staff1440.png" width="930" alt="Staff">

<img src="docs/images/profit1440.png" width="930" alt="Product margin">

<img src="docs/images/stores1440.png" width="930" alt="Store margin">

<img src="docs/images/audit1440.png" width="930" alt="Audit">

## Test with a disposable empty database only

```sh
npx playwright install chromium
WEB_PORT=18902 node scripts/init-env.js .env.qa
docker compose -p timerqa --env-file .env.qa up -d --build --wait --wait-timeout 240
TIMER_ENV=.env.qa CHANNEL=chromium npm test
docker compose -p timerqa --env-file .env.qa stop
```

## Support and terms

Include versions, steps and sanitized screenshots in [issues](https://github.com/zhuatech-han/zhuatech-timerdesk/issues). Include regression tests with contributions. Report security concerns privately to [han@zhuatech.cn](mailto:han@zhuatech.cn).

The source is available for personal study, technical research and non-commercial exchange. Commercial use, enterprise deployment and custom development require prior written authorization. Provided as is without warranty under the [ZhuaTech Non-Commercial Source License](LICENSE). [Third-party terms](vendor/README.md) remain in effect. Design process adapted from [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).


| WeChat zhuatech | WeChat zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="WeChat zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="WeChat zhuatech2"> |
