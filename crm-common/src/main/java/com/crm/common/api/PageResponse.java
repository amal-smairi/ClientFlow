package com.crm.common.api;
import java.util.*;
public class PageResponse<T> {
 private final List<T> content;private final long totalElements;private final int number,size,totalPages;
 public PageResponse(List<T> content,long total,int number,int size){this.content=new ArrayList<>(content);this.totalElements=total;this.number=number;this.size=size;this.totalPages=(int)Math.ceil((double)total/size);}
 public List<T> getContent(){return Collections.unmodifiableList(content);}public long getTotalElements(){return totalElements;}public int getNumber(){return number;}public int getSize(){return size;}public int getTotalPages(){return totalPages;}
}
