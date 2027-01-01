import { zipSync, strToU8 } from "fflate";
import { labels, show, currency, numeric } from "./model";
export function download(kind, title, rows) {
  if (!rows.length) throw Error("当前无可导出记录");
  const ns = "http://schemas.openxmlformats.org/",
    main = ns + "spreadsheetml/2006/main",
    rel = ns + "officeDocument/2006/relationships";
  const links = (target, type) =>
    strToU8(
      '<Relationships xmlns="' +
        ns +
        'package/2006/relationships"><Relationship Id="rId1" Type="' +
        rel +
        "/" +
        type +
        '" Target="' +
        target +
        '"/></Relationships>',
    );
  const keys = Object.keys(rows[0]).filter(
    (k) => !["revision", "code"].includes(k) && labels[k],
  );
  const cell = (v) =>
    typeof v === "number" && Number.isFinite(v)
      ? "<c><v>" + v + "</v></c>"
      : '<c t="inlineStr"><is><t>' +
        String(v)
          .replaceAll("&", "&amp;")
          .replaceAll("<", "&lt;")
          .replaceAll(">", "&gt;") +
        "</t></is></c>";
  const row = (arr) => "<row>" + arr.map(cell).join("") + "</row>";
  const content =
    row(keys.map((k) => labels[k])) +
    rows
      .map((r) =>
        row(
          keys.map((k) =>
            currency.includes(k)
              ? Number(r[k]) / 100
              : numeric.includes(k) && r[k] != null
                ? Number(r[k])
                : kind === "template"
                  ? r[k]
                  : show(r, k),
          ),
        ),
      )
      .join("");
  const bytes = zipSync({
    "[Content_Types].xml": strToU8(
      '<Types xmlns="' +
        ns +
        'package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>',
    ),
    "_rels/.rels": links("xl/workbook.xml", "officeDocument"),
    "xl/workbook.xml": strToU8(
      '<workbook xmlns="' +
        main +
        '" xmlns:r="' +
        rel +
        '"><sheets><sheet name="' +
        title +
        '" sheetId="1" r:id="rId1"/></sheets></workbook>',
    ),
    "xl/_rels/workbook.xml.rels": links("worksheets/sheet1.xml", "worksheet"),
    "xl/worksheets/sheet1.xml": strToU8(
      '<worksheet xmlns="' +
        main +
        '"><cols><col min="1" max="32" width="22" customWidth="1"/></cols><sheetData>' +
        content +
        "</sheetData></worksheet>",
    ),
  });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([bytes]));
  a.download = title + ".xlsx";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 3000);
}
