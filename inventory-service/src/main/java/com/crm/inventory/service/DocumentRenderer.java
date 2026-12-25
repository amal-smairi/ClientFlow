package com.crm.inventory.service;

import com.crm.common.api.ApiException;
import com.crm.common.records.ModuleCatalog;
import java.util.*;

/** Deterministic, escaped HTML document; prints and downloads without external assets. */
public final class DocumentRenderer {
    private DocumentRenderer(){}
    public static String html(String module,Map<String,Object> document) {
        if(!Arrays.asList("quotes","sales-orders","purchase-orders","invoices").contains(module))throw ApiException.notFound();
        String label=ModuleCatalog.get(module).getLabel();
        StringBuilder out=new StringBuilder("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>");
        out.append(escape(document.get("documentNumber"))).append("</title><style>body{font:14px/1.5 system-ui,sans-serif;color:#17191c;margin:40px auto;padding:24px;max-width:1000px}h1{font:32px Georgia,serif;margin:8px 0}.brand{font-weight:600}.muted{color:#555b65}header{border-bottom:2px solid #fbe1d1;padding-bottom:24px}table{width:100%;border-collapse:collapse;margin:28px 0}th,td{padding:10px 8px;border-bottom:1px solid #ddd;text-align:left}th{background:#f2f2f3}.number{text-align:right}.totals{margin-left:auto;max-width:340px}.totals p{display:flex;justify-content:space-between;gap:24px}.grand{font-weight:700;font-size:18px;border-top:2px solid #17191c;padding-top:12px}.terms{white-space:pre-wrap}footer{margin-top:40px;font-size:12px;color:#555b65}@media print{body{margin:0;max-width:none;padding:10mm}tr{break-inside:avoid}thead{display:table-header-group}}</style></head><body><header><div class=\"brand\">CRM</div><h1>");
        out.append(escape(label.endsWith("s")?label.substring(0,label.length()-1):label)).append("</h1><strong>").append(escape(document.get("subject"))).append("</strong><p class=\"muted\">").append(escape(document.get("documentNumber"))).append(" · ").append(escape(document.get("status"))).append("</p>");
        for(String field:Arrays.asList("validUntil","dueDate"))if(document.get(field)!=null)out.append("<p>").append(field.equals("validUntil")?"Valid until: ":"Due: ").append(escape(document.get(field))).append("</p>");
        out.append("</header><table><thead><tr><th>Product / description</th><th class=\"number\">Quantity</th><th class=\"number\">Unit price</th><th class=\"number\">Discount</th><th class=\"number\">Tax</th><th class=\"number\">Total</th></tr></thead><tbody>");
        Object lines=document.get("lineItems");if(!(lines instanceof List))throw ApiException.invalid("The document has no product lines.");
        for(Object entry:(List<?>)lines){if(!(entry instanceof Map))throw ApiException.invalid("Invalid stored product line.");Map<?,?> line=(Map<?,?>)entry;out.append("<tr><td>").append(escape(line.get("description"))).append("</td>");for(String field:Arrays.asList("quantity","listPrice","discountAmount","taxAmount","total"))out.append("<td class=\"number\">").append(field.equals("quantity")?escape(line.get(field)):money(line.get(field),document.get("currency"))).append("</td>");out.append("</tr>");}
        out.append("</tbody></table><div class=\"totals\">");String currency=escape(document.get("currency"));
        for(String[] total:new String[][]{{"subTotal","Subtotal"},{"discountTotal","Discount"},{"taxTotal","Tax"},{"grandTotal","Total"}})out.append("<p").append(total[0].equals("grandTotal")?" class=\"grand\"":"").append("><span>").append(total[1]).append("</span><span>").append(currency).append(" ").append(money(document.get(total[0]),document.get("currency"))).append("</span></p>");
        out.append("</div>");if(document.get("terms")!=null)out.append("<h2>Terms and conditions</h2><p class=\"terms\">").append(escape(document.get("terms"))).append("</p>");
        out.append("<footer>Record ").append(escape(document.get("id"))).append(" · version ").append(escape(document.get("version"))).append(". Amounts use line-level rounding to the currency's minor unit.</footer></body></html>");return out.toString();
    }
    private static String money(Object value,Object currency){if(value==null)return "";int scale=Math.max(0,Currency.getInstance(currency.toString()).getDefaultFractionDigits());return new java.math.BigDecimal(value.toString()).setScale(scale,java.math.RoundingMode.HALF_UP).toPlainString();}
    private static String escape(Object value){return value==null?"":value.toString().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
}
