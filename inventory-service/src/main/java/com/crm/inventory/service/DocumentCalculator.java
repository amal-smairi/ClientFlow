package com.crm.inventory.service;
import com.crm.common.api.ApiException;import java.util.*;import java.math.*;
public final class DocumentCalculator {
 private DocumentCalculator(){}
 public static Map<String,Object> calculate(List<Map<String,Object>> input,String currency){
 Currency unit;try{unit=Currency.getInstance(currency);}catch(IllegalArgumentException e){throw ApiException.invalid("A valid ISO currency is required.");}
 int scale=Math.max(0,unit.getDefaultFractionDigits());BigDecimal subtotal=BigDecimal.ZERO,discount=BigDecimal.ZERO,tax=BigDecimal.ZERO;List<Map<String,Object>> lines=new ArrayList<>();
 if(input.isEmpty()||input.size()>200)throw ApiException.invalid("Add between 1 and 200 product lines.");
 for(Map<String,Object> original:input){
 Map<String,Object> line=new LinkedHashMap<>(original);BigDecimal quantity=decimal(line.get("quantity"),"Quantity");if(quantity.signum()<=0||quantity.scale()>4)throw ApiException.invalid("Quantity must be positive with at most four decimal places.");
 BigDecimal price=decimal(line.get("listPrice"),"List price");BigDecimal discountPercent=decimal(line.getOrDefault("discountPercent",0),"Discount");BigDecimal taxPercent=decimal(line.getOrDefault("taxPercent",0),"Tax");
 if(price.signum()<0||discountPercent.signum()<0||discountPercent.compareTo(new BigDecimal("100"))>0||taxPercent.signum()<0||taxPercent.compareTo(new BigDecimal("100"))>0)throw ApiException.invalid("Prices must be nonnegative and percentages between 0 and 100.");
 BigDecimal amount=quantity.multiply(price).setScale(scale,RoundingMode.HALF_UP);BigDecimal reduction=amount.multiply(discountPercent).movePointLeft(2).setScale(scale,RoundingMode.HALF_UP);BigDecimal taxable=amount.subtract(reduction);BigDecimal lineTax=taxable.multiply(taxPercent).movePointLeft(2).setScale(scale,RoundingMode.HALF_UP);
 line.put("quantity",quantity);line.put("listPrice",price);line.put("amount",amount);line.put("discountPercent",discountPercent);line.put("taxPercent",taxPercent);line.put("discountAmount",reduction);line.put("taxAmount",lineTax);line.put("total",taxable.add(lineTax));lines.add(line);subtotal=subtotal.add(amount);discount=discount.add(reduction);tax=tax.add(lineTax);
 }
 Map<String,Object> out=new LinkedHashMap<>();out.put("lineItems",lines);out.put("subTotal",subtotal);out.put("discountTotal",discount);out.put("taxTotal",tax);out.put("grandTotal",subtotal.subtract(discount).add(tax));out.put("currency",unit.getCurrencyCode());return out;
 }
 public static BigDecimal decimal(Object value,String field){if(value==null)throw ApiException.invalid(field+" is required.");try{if(value.toString().length()>128)throw ApiException.invalid(field+" is too long.");BigDecimal d=new BigDecimal(value.toString());if(d.precision()>24||d.scale()>8||(long)d.precision()-d.scale()>20)throw ApiException.invalid(field+" is too precise.");return d;}catch(NumberFormatException e){throw ApiException.invalid(field+" must be numeric.");}}
}
