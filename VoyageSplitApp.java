package com.voyagesplit;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

// pom.xml deps: spring-boot-starter-web, spring-boot-starter-data-jpa, h2 (or sqlite-jdbc)
@SpringBootApplication
public class VoyageSplitApp { public static void main(String[] a) { SpringApplication.run(VoyageSplitApp.class, a); } }

@Entity class Expense {
  @Id @GeneratedValue Long id; String title, category, payer, date, location;
  BigDecimal amount; Double lat, lng;
  @ElementCollection Map<String, BigDecimal> owed = new HashMap<>();
  public Long getId(){return id;} public String getTitle(){return title;} public void setTitle(String t){title=t;}
  public String getCategory(){return category;} public void setCategory(String c){category=c;}
  public String getPayer(){return payer;} public void setPayer(String p){payer=p;}
  public String getDate(){return date;} public void setDate(String d){date=d;}
  public String getLocation(){return location;} public void setLocation(String l){location=l;}
  public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal a){amount=a;}
  public Double getLat(){return lat;} public void setLat(Double v){lat=v;} public Double getLng(){return lng;} public void setLng(Double v){lng=v;}
  public Map<String,BigDecimal> getOwed(){return owed;} public void setOwed(Map<String,BigDecimal> o){owed=o;}
}
@Entity class Spot {
  @Id @GeneratedValue Long id; String name, category, tip; Integer price; Double lat, lng;
  double ratingSum; int ratingCount;
  public Long getId(){return id;} public String getName(){return name;} public void setName(String n){name=n;}
  public String getCategory(){return category;} public void setCategory(String c){category=c;}
  public String getTip(){return tip;} public void setTip(String t){tip=t;} public Integer getPrice(){return price;} public void setPrice(Integer p){price=p;}
  public Double getLat(){return lat;} public void setLat(Double v){lat=v;} public Double getLng(){return lng;} public void setLng(Double v){lng=v;}
  public double getRatingSum(){return ratingSum;} public int getRatingCount(){return ratingCount;}
  public double getScore(){ double R = ratingCount==0?0:ratingSum/ratingCount; return (R*ratingCount + 4.2*2.0)/(ratingCount+2.0); }
}
interface ExpenseRepo extends JpaRepository<Expense, Long> {}
interface SpotRepo extends JpaRepository<Spot, Long> {}

record Transfer(String from, String to, BigDecimal amount) {}
record Rating(int stars) {}

@Service class SettlementService {
  List<Transfer> settle(List<Expense> list) {
    Map<String, BigDecimal> bal = new HashMap<>();
    for (Expense e : list) {
      bal.merge(e.payer, e.amount, BigDecimal::add);
      e.owed.forEach((p, v) -> bal.merge(p, v.negate(), BigDecimal::add));
    }
    var cr = new ArrayList<Map.Entry<String, BigDecimal>>(); var de = new ArrayList<Map.Entry<String, BigDecimal>>();
    bal.forEach((p, v) -> { v = v.setScale(2, RoundingMode.HALF_UP);
      if (v.signum() > 0) cr.add(new AbstractMap.SimpleEntry<>(p, v)); else if (v.signum() < 0) de.add(new AbstractMap.SimpleEntry<>(p, v.negate())); });
    List<Transfer> out = new ArrayList<>();
    while (!cr.isEmpty() && !de.isEmpty()) {
      cr.sort((a, b) -> b.getValue().compareTo(a.getValue())); de.sort((a, b) -> b.getValue().compareTo(a.getValue()));
      var c = cr.get(0); var d = de.get(0); BigDecimal m = c.getValue().min(d.getValue());
      out.add(new Transfer(d.getKey(), c.getKey(), m));
      c.setValue(c.getValue().subtract(m)); d.setValue(d.getValue().subtract(m));
      if (c.getValue().signum() == 0) cr.remove(0); if (d.getValue().signum() == 0) de.remove(0);
    }
    return out;
  }
}

@RestController @CrossOrigin class ApiController {
  final ExpenseRepo ex; final SpotRepo sp; final SettlementService svc;
  ApiController(ExpenseRepo e, SpotRepo s, SettlementService v) { ex = e; sp = s; svc = v; }
  @PostMapping("/expenses") Expense add(@RequestBody Expense e) {
    BigDecimal sum = e.owed.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    if (sum.subtract(e.amount).abs().compareTo(new BigDecimal("0.01")) > 0) throw new IllegalArgumentException("Shares must sum to amount");
    return ex.save(e); }
  @GetMapping("/expenses") List<Expense> all() { return ex.findAll(); }
  @GetMapping("/settlements") List<Transfer> settle() { return svc.settle(ex.findAll()); }
  @PostMapping("/spots") Spot addSpot(@RequestBody Spot s) { return sp.save(s); }
  @GetMapping("/spots") List<Spot> spots() { var l = sp.findAll(); l.sort(Comparator.comparingDouble(Spot::getScore).reversed()); return l; }
  @PostMapping("/spots/{id}/reviews") Spot rate(@PathVariable Long id, @RequestBody Rating r) {
    Spot s = sp.findById(id).orElseThrow(); s.ratingSum += r.stars(); s.ratingCount++; return sp.save(s); }
}
