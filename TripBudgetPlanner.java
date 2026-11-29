import java.util.*;

/** ATLASWAY trip data model + greedy minimal-debt settlement. Run: javac TripBudgetPlanner.java && java TripBudgetPlanner */
public class TripBudgetPlanner {
    public record Expense(String title, String payer, long cents, Map<String, Long> owed) {}
    public record Transfer(String from, String to, long cents) {
        @Override public String toString() { return String.format("%s pays %s $%.2f", from, to, cents / 100.0); }
    }

    private final List<Expense> expenses = new ArrayList<>();

    /** Equal split; leftover cents go to the first people so shares always sum exactly. */
    public void addEqual(String title, String payer, double amount, List<String> people) {
        long total = Math.round(amount * 100), base = total / people.size(), rem = total % people.size();
        Map<String, Long> owed = new LinkedHashMap<>();
        for (int i = 0; i < people.size(); i++) owed.put(people.get(i), base + (i < rem ? 1 : 0));
        expenses.add(new Expense(title, payer, total, owed));
    }

    public void addExact(String title, String payer, Map<String, Double> shares) {
        Map<String, Long> owed = new LinkedHashMap<>();
        long total = 0;
        for (var e : shares.entrySet()) { long c = Math.round(e.getValue() * 100); owed.put(e.getKey(), c); total += c; }
        expenses.add(new Expense(title, payer, total, owed));
    }

    public Map<String, Long> balances() {
        Map<String, Long> bal = new TreeMap<>();
        for (Expense e : expenses) {
            bal.merge(e.payer(), e.cents(), Long::sum);
            e.owed().forEach((p, v) -> bal.merge(p, -v, Long::sum));
        }
        return bal;
    }

    /** Greedy: largest debtor pays largest creditor. At most N-1 transfers. */
    public List<Transfer> settle() {
        List<long[]> cr = new ArrayList<>(), de = new ArrayList<>();
        List<String> names = new ArrayList<>(balances().keySet());
        Map<String, Long> bal = balances();
        for (int i = 0; i < names.size(); i++) {
            long v = bal.get(names.get(i));
            if (v > 0) cr.add(new long[]{i, v}); else if (v < 0) de.add(new long[]{i, -v});
        }
        List<Transfer> out = new ArrayList<>();
        while (!cr.isEmpty() && !de.isEmpty()) {
            cr.sort((a, b) -> Long.compare(b[1], a[1]));
            de.sort((a, b) -> Long.compare(b[1], a[1]));
            long m = Math.min(cr.get(0)[1], de.get(0)[1]);
            out.add(new Transfer(names.get((int) de.get(0)[0]), names.get((int) cr.get(0)[0]), m));
            cr.get(0)[1] -= m; de.get(0)[1] -= m;
            cr.removeIf(x -> x[1] == 0); de.removeIf(x -> x[1] == 0);
        }
        return out;
    }

    public static void main(String[] args) {
        TripBudgetPlanner t = new TripBudgetPlanner();
        List<String> crew = List.of("Alex", "Maya", "Sam");
        t.addEqual("Hotel", "Alex", 240.00, crew);
        t.addEqual("Dinner", "Maya", 90.00, crew);
        t.addExact("Taxi", "Sam", Map.of("Alex", 10.0, "Maya", 25.0));
        List<Transfer> plan = t.settle();
        plan.forEach(System.out::println);
        if (plan.size() > crew.size() - 1) throw new AssertionError("more than N-1 transfers");
        System.out.println("OK: " + plan.size() + " transfer(s) for " + crew.size() + " people");
    }
}
