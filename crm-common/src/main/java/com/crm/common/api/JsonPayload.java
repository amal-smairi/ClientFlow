package com.crm.common.api;
/** Resource bounds before the JSON parser; syntax remains the parser's responsibility. */
public final class JsonPayload {
 private JsonPayload(){}
 public static void validate(byte[] bytes,int maxBytes,int maxDepth){
  if(bytes.length>maxBytes)throw new ApiException(413,"PAYLOAD_TOO_LARGE","Request exceeds its supported size.");
  boolean quoted=false,escaped=false;int depth=0;long expandedNumbers=0;
  for(int i=0;i<bytes.length;i++){byte value=bytes[i];if(quoted){if(escaped)escaped=false;else if(value=='\\')escaped=true;else if(value=='"')quoted=false;continue;}if(value=='"'){quoted=true;continue;}if(value=='{'||value=='['){if(++depth>maxDepth)throw ApiException.invalid("JSON nesting exceeds the supported depth.");}else if(value=='}'||value==']'){if(--depth<0)throw ApiException.invalid("Invalid JSON structure.");}
   else if(value=='-'||value>='0'&&value<='9'){
    int end=i+1;while(end<bytes.length&&numberCharacter(bytes[end]))end++;
    if(end-i>128)throw ApiException.invalid("JSON numeric literals exceed the supported length.");
    try{java.math.BigDecimal number=new java.math.BigDecimal(new String(bytes,i,end-i,java.nio.charset.StandardCharsets.US_ASCII));long scale=number.scale(),precision=number.precision();if(scale < -1024||scale>1024)throw ApiException.invalid("JSON numeric exponents exceed the supported range.");expandedNumbers+=Math.max(1,precision-scale)+Math.max(0,scale)+2;if(expandedNumbers>(long)maxBytes*2)throw ApiException.invalid("JSON numeric expansion exceeds the supported size.");}catch(NumberFormatException e){throw ApiException.invalid("Invalid JSON numeric literal.");}
    i=end-1;
   }
  }
 }
 private static boolean numberCharacter(byte value){return value>='0'&&value<='9'||value=='.'||value=='e'||value=='E'||value=='+'||value=='-';}
}
