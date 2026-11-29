// Greedy cash-flow debt minimization (<= N-1 transfers), integer cents. C++17.
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <map>
#include <string>
#include <vector>

struct Transfer { std::string from, to; long long cents; };
using Balances = std::map<std::string, long long>;

std::vector<Transfer> settle(const Balances& bal) {
    std::vector<std::pair<std::string, long long>> cr, de;
    for (const auto& [p, v] : bal) {
        if (v > 0) cr.push_back({p, v});
        else if (v < 0) de.push_back({p, -v});
    }
    auto cmp = [](const auto& a, const auto& b) { return a.second < b.second; };
    std::vector<Transfer> out;
    while (!cr.empty() && !de.empty()) {
        auto c = std::max_element(cr.begin(), cr.end(), cmp);
        auto d = std::max_element(de.begin(), de.end(), cmp);
        long long m = std::min(c->second, d->second);
        out.push_back({d->first, c->first, m});
        c->second -= m;
        d->second -= m;
        if (c->second == 0) cr.erase(c);
        if (d->second == 0) de.erase(d);
    }
    return out;
}

static int failures = 0;

void check(const char* name, const Balances& bal) {
    long long sum = 0;
    for (const auto& kv : bal) sum += kv.second;
    auto plan = settle(bal);
    Balances after = bal;
    for (const auto& t : plan) { after[t.from] += t.cents; after[t.to] -= t.cents; }
    bool zero = true;
    for (const auto& kv : after) zero = zero && kv.second == 0;
    bool ok = sum == 0 && zero && plan.size() + 1 <= std::max<size_t>(bal.size(), 1) + 0;
    std::printf("[%s] %s: %zu transfer(s) for %zu people\n", ok ? "PASS" : "FAIL", name, plan.size(), bal.size());
    for (const auto& t : plan) std::printf("    %s pays %s $%.2f\n", t.from.c_str(), t.to.c_str(), t.cents / 100.0);
    if (!ok) failures++;
}

int main() {
    check("one payer, equal split", {{"Alex", 9000}, {"Maya", -4500}, {"Sam", -4500}});
    check("chain collapses to one transfer", {{"A", 100}, {"B", 0}, {"C", -100}});
    check("five people", {{"A", 5000}, {"B", 3000}, {"C", -2000}, {"D", -4000}, {"E", -2000}});
    check("already settled", {{"A", 0}, {"B", 0}});
    std::puts(failures ? "SOME TESTS FAILED" : "ALL TESTS PASSED");
    return failures ? EXIT_FAILURE : EXIT_SUCCESS;
}
