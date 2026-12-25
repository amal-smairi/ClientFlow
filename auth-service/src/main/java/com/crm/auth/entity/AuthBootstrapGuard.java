package com.crm.auth.entity;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
@Entity @Table(name="auth_bootstrap_guard")
public class AuthBootstrapGuard {
    @Id private Integer id;
    public Integer getId() { return id; }
    public void setId(Integer id) { this.id=id; }
}
