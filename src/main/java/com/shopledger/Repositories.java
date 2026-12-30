package com.shopledger;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import java.time.Instant;
interface ShopRepo extends JpaRepository<Shop,Long>{} interface UserRepo extends JpaRepository<AppUser,Long>{Optional<AppUser> findByUsername(String username);}
interface ProductRepo extends JpaRepository<Product,Long>{List<Product> findByShopIdOrderByName(Long id); Optional<Product> findByIdAndShopId(Long id,Long shop);}
interface CustomerRepo extends JpaRepository<Customer,Long>{List<Customer> findByShopIdOrderByName(Long id); Optional<Customer> findByIdAndShopId(Long id,Long shop);}
interface SaleRepo extends JpaRepository<Sale,Long>{Optional<Sale> findByShopIdAndApprovalKey(Long shop,String key); List<Sale> findByShopIdAndCreatedAtBetweenOrderByCreatedAtDesc(Long shop,Instant from,Instant to);}
interface PaymentRepo extends JpaRepository<Payment,Long>{List<Payment> findByShopIdAndCustomerIdOrderByPaidAtDesc(Long shop,Long customer);}
interface DraftRepo extends JpaRepository<SaleDraft,Long>{Optional<SaleDraft> findByIdAndShopId(Long id,Long shop);}
interface AuditRepo extends JpaRepository<DraftAudit,Long>{}
