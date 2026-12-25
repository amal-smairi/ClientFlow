package com.crm.auth.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.crm.auth.entity.Role;
import com.crm.auth.repository.RoleRepository;

/**
 * Seeds default roles into the database on first startup.
 */
@Component
@org.springframework.transaction.annotation.Transactional
public class DataSeeder implements CommandLineRunner {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private com.crm.auth.repository.PermissionRepository permissionRepository;

    @Override
    public void run(String... args) {
        // Seed Permissions
        String[] permissions = {
                "READ_CUSTOMERS", "WRITE_CUSTOMERS", "DELETE_CUSTOMERS",
                "READ_DEALS", "WRITE_DEALS", "DELETE_DEALS",
                "READ_TICKETS", "WRITE_TICKETS", "DELETE_TICKETS",
                "READ_CAMPAIGNS", "WRITE_CAMPAIGNS", "DELETE_CAMPAIGNS",
                "MANAGE_USERS", "VIEW_ANALYTICS",
                "READ_LEADS", "WRITE_LEADS", "DELETE_LEADS",
                "READ_ACTIVITIES", "WRITE_ACTIVITIES", "DELETE_ACTIVITIES",
                "READ_CONTACTS", "WRITE_CONTACTS", "DELETE_CONTACTS",
                "READ_ACCOUNTS", "WRITE_ACCOUNTS", "DELETE_ACCOUNTS",
                "READ_PLATFORM", "WRITE_PLATFORM", "READ_INVENTORY", "WRITE_INVENTORY",
                "READ_WORKFLOWS", "WRITE_WORKFLOWS", "READ_REPORTS", "WRITE_REPORTS",
                "READ_DOCUMENTS", "WRITE_DOCUMENTS",
                "READ_PRODUCTS", "WRITE_PRODUCTS", "DELETE_PRODUCTS",
                "READ_VENDORS", "WRITE_VENDORS", "DELETE_VENDORS",
                "READ_PRICE_BOOKS", "WRITE_PRICE_BOOKS", "DELETE_PRICE_BOOKS",
                "READ_QUOTES", "WRITE_QUOTES", "DELETE_QUOTES",
                "READ_SALES_ORDERS", "WRITE_SALES_ORDERS", "DELETE_SALES_ORDERS",
                "READ_PURCHASE_ORDERS", "WRITE_PURCHASE_ORDERS", "DELETE_PURCHASE_ORDERS",
                "READ_INVOICES", "WRITE_INVOICES", "DELETE_INVOICES",
                "READ_CPQ", "WRITE_CPQ", "DELETE_CPQ"
        };

        for (String permName : permissions) {
            if (!permissionRepository.findByName(permName).isPresent()) {
                com.crm.auth.entity.Permission permission = new com.crm.auth.entity.Permission();
                permission.setName(permName);
                permission.setDescription("Permission to " + permName.toLowerCase().replace('_', ' '));
                permissionRepository.save(permission);
                System.out.println("Seeded permission: " + permName);
            }
        }

        // Seed Roles and Assign Permissions
        for (Role.RoleName roleName : Role.RoleName.values()) {
            java.util.Optional<Role> existingRole = roleRepository.findByName(roleName);
            if (existingRole.isPresent()) {
                continue; // Preserve deliberately configured profile permissions on restart.
            }
            Role role = new Role();

            // If new role, set name
            if (role.getName() == null) {
                role.setName(roleName);
            }

            // Defaults apply only when a role is first created.
            java.util.Set<com.crm.auth.entity.Permission> rolePermissions = new java.util.HashSet<>(
                    role.getPermissions());

            // Assign permissions based on role
            if (roleName == Role.RoleName.ROLE_ADMIN) {
                // Admin gets EVERYTHING
                rolePermissions.addAll(permissionRepository.findAll());
            } else if (roleName == Role.RoleName.ROLE_SALES) {
                // Sales: Can Read AND Edit Customers, but NOT Delete
                addPermission(rolePermissions, "READ_CUSTOMERS");
                addPermission(rolePermissions, "WRITE_CUSTOMERS"); // Added back
                addPermission(rolePermissions, "READ_DEALS");
                addPermission(rolePermissions, "WRITE_DEALS");
                addPermission(rolePermissions, "READ_LEADS");
                addPermission(rolePermissions, "WRITE_LEADS");
                addPermission(rolePermissions, "READ_CONTACTS");
                addPermission(rolePermissions, "WRITE_CONTACTS");
                addPermission(rolePermissions, "READ_ACCOUNTS");
                addPermission(rolePermissions, "WRITE_ACCOUNTS");
                addPermission(rolePermissions, "READ_ACTIVITIES");
                addPermission(rolePermissions, "WRITE_ACTIVITIES");
                addPermission(rolePermissions, "READ_DOCUMENTS");
                addPermission(rolePermissions, "WRITE_DOCUMENTS");
                for (String permission : new String[]{"READ_PRODUCTS", "READ_PRICE_BOOKS", "READ_QUOTES", "WRITE_QUOTES", "READ_SALES_ORDERS", "WRITE_SALES_ORDERS", "READ_INVOICES"}) addPermission(rolePermissions, permission);
            } else if (roleName == Role.RoleName.ROLE_SUPPORT) {
                addPermission(rolePermissions, "READ_PRODUCTS");
                // Support: Can Read AND Edit Customers
                addPermission(rolePermissions, "READ_CUSTOMERS");
                addPermission(rolePermissions, "WRITE_CUSTOMERS"); // Added back
                addPermission(rolePermissions, "READ_TICKETS");
                addPermission(rolePermissions, "WRITE_TICKETS");
                addPermission(rolePermissions, "READ_LEADS");
                addPermission(rolePermissions, "READ_CONTACTS");
                addPermission(rolePermissions, "READ_ACCOUNTS");
                addPermission(rolePermissions, "READ_ACTIVITIES");
                addPermission(rolePermissions, "WRITE_ACTIVITIES");
            } else if (roleName == Role.RoleName.ROLE_MARKETING) {
                addPermission(rolePermissions, "READ_PRODUCTS");
                // Marketing: Can Read AND Edit Customers
                addPermission(rolePermissions, "READ_CUSTOMERS");
                addPermission(rolePermissions, "WRITE_CUSTOMERS"); // Added back
                addPermission(rolePermissions, "READ_CAMPAIGNS");
                addPermission(rolePermissions, "WRITE_CAMPAIGNS");
                addPermission(rolePermissions, "READ_LEADS");
                addPermission(rolePermissions, "READ_CONTACTS");
                addPermission(rolePermissions, "READ_ACTIVITIES");
                addPermission(rolePermissions, "WRITE_ACTIVITIES");
            }

            // Persist the initial role profile without resetting existing profiles.
            role.setPermissions(rolePermissions);
            roleRepository.save(role);
            System.out.println("Seeded/Updated role: " + roleName);
        }

        // Default Admin seeding removed as per request
    }

    private void addPermission(java.util.Set<com.crm.auth.entity.Permission> set, String name) {
        permissionRepository.findByName(name).ifPresent(set::add);
    }
}
