package com.protectyou.claims.config;

import com.protectyou.claims.domain.*;
import com.protectyou.claims.repository.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** Seeds a realistic caseload across six markets on first start (empty DB only). Disabled in tests. */
@Component
@Profile("!test")
public class DemoDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private record Market(String code, String currency, String[] names) {}

    private static final List<Market> MARKETS = List.of(
            new Market("US", "USD", new String[]{"Dana Whitfield", "Marcus Lee", "Priya Raman", "Tom Becker"}),
            new Market("GB", "GBP", new String[]{"Oliver Hughes", "Fiona Clarke", "Raj Patel", "Sophie Turner"}),
            new Market("DE", "EUR", new String[]{"Lena Vogel", "Jonas Keller", "Mira Schulz", "Felix Braun"}),
            new Market("FR", "EUR", new String[]{"Camille Laurent", "Hugo Moreau", "Ines Girard", "Luc Fontaine"}),
            new Market("AU", "AUD", new String[]{"Chloe Nguyen", "Liam O'Brien", "Zoe Campbell", "Jack Morrison"}),
            new Market("SG", "SGD", new String[]{"Wei Ling Tan", "Arjun Nair", "Mei Chen", "Daniel Lim"}));

    private static final String[] MOTOR = {
            "Rear-ended at traffic lights, bumper and boot damage.",
            "Windscreen cracked by road debris on the motorway.",
            "Side-swipe in a car park, driver door and wing mirror damaged.",
            "Vehicle stolen overnight from outside the policyholder's home.",
            "Hail damage to bonnet and roof."};
    private static final String[] PROPERTY = {
            "Burst pipe flooded the kitchen and hallway.",
            "Storm damage to roof tiles with water ingress in the loft.",
            "Kitchen fire, smoke damage throughout the ground floor.",
            "Break-in, rear door forced and electronics stolen.",
            "Subsidence cracks appearing on the rear extension."};

    private final AdjusterRepository adjusters;
    private final RepairerRepository repairers;
    private final PolicyRepository policies;
    private final ClaimantRepository claimants;
    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final ClaimsProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;

    public DemoDataSeeder(AdjusterRepository adjusters, RepairerRepository repairers, PolicyRepository policies,
                          ClaimantRepository claimants, ClaimRepository claims, ClaimEventRepository events,
                          ClaimsProperties props, Clock clock, PlatformTransactionManager txm) {
        this.adjusters = adjusters;
        this.repairers = repairers;
        this.policies = policies;
        this.claimants = claimants;
        this.claims = claims;
        this.events = events;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(txm);
    }

    @Override
    public void run(String... args) {
        if (!props.seedDemoData() || adjusters.count() > 0) return;
        tx.executeWithoutResult(s -> seed());
        log.info("Seeded demo data: {} claims", claims.count());
    }

    private void seed() {
        Random rnd = new Random(42);
        Instant now = clock.instant();

        List<Adjuster> adj = adjusters.saveAll(List.of(
                new Adjuster("Alex Morgan", "alex.morgan@protectyou.example"),
                new Adjuster("Sam Rivera", "sam.rivera@protectyou.example"),
                new Adjuster("Jordan Patel", "jordan.patel@protectyou.example")));

        for (Market m : MARKETS) {
            repairers.save(new Repairer(m.code() + " AutoFix Partners", m.code(), "autofix." + m.code().toLowerCase() + "@partner.example"));
            repairers.save(new Repairer(m.code() + " HomeRestore Ltd", m.code(), "restore." + m.code().toLowerCase() + "@partner.example"));
        }

        ClaimStatus[] statuses = {ClaimStatus.NEW, ClaimStatus.UNDER_REVIEW, ClaimStatus.UNDER_REVIEW,
                ClaimStatus.INFO_REQUESTED, ClaimStatus.APPROVED, ClaimStatus.APPROVED, ClaimStatus.SETTLED,
                ClaimStatus.DENIED, ClaimStatus.CLOSED};
        Priority[] priorities = Priority.values();

        for (int i = 1; i <= 48; i++) {
            Market m = MARKETS.get(i % MARKETS.size());
            ClaimType type = rnd.nextInt(10) < 6 ? ClaimType.MOTOR : ClaimType.PROPERTY;
            ClaimStatus status = statuses[rnd.nextInt(statuses.length)];

            Policy p = new Policy();
            p.setPolicyNumber("PY-" + m.code() + "-" + (100000 + i * 37));
            p.setProductType(type == ClaimType.MOTOR ? "MOTOR_COMPREHENSIVE" : "HOME_BUILDINGS");
            p.setMarket(m.code());
            p.setCurrency(m.currency());
            BigDecimal limit = BigDecimal.valueOf(type == ClaimType.MOTOR ? 25_000 + rnd.nextInt(5) * 5_000
                    : 100_000 + rnd.nextInt(5) * 50_000);
            p.setCoverageLimit(limit);
            p.setDeductible(BigDecimal.valueOf(250 + rnd.nextInt(4) * 250));
            p.setStartDate(LocalDate.now(clock).minusMonths(8));
            p.setEndDate(LocalDate.now(clock).plusMonths(4));
            policies.save(p);

            Claimant cl = claimants.save(new Claimant(m.names()[rnd.nextInt(m.names().length)],
                    "claimant" + i + "@mail.example", "+00 555 01" + String.format("%02d", i)));

            Claim c = new Claim();
            c.setClaimNumber("CLM-" + m.code() + "-" + String.format("%05d", 1000 + i));
            c.setClaimType(type);
            c.setStatus(status);
            c.setPriority(priorities[rnd.nextInt(priorities.length)]);
            c.setMarket(m.code());
            c.setCurrency(m.currency());
            c.setPolicy(p);
            c.setClaimant(cl);
            c.setAdjuster(adj.get(i % adj.size()));
            String[] pool = type == ClaimType.MOTOR ? MOTOR : PROPERTY;
            c.setDescription(pool[rnd.nextInt(pool.length)]);
            int ageDays = status == ClaimStatus.NEW ? rnd.nextInt(8) : 1 + rnd.nextInt(25);
            Instant reported = now.minus(Duration.ofDays(ageDays)).minus(Duration.ofHours(rnd.nextInt(20)));
            c.setReportedAt(reported);
            c.setLossDate(reported.atZone(ZoneOffset.UTC).toLocalDate().minusDays(1 + rnd.nextInt(3)));
            c.setCreatedAt(reported);
            c.setUpdatedAt(reported.plus(Duration.ofHours(rnd.nextInt(48))));

            BigDecimal reserve = BigDecimal.ZERO;
            BigDecimal paid = BigDecimal.ZERO;
            if (status != ClaimStatus.NEW && status != ClaimStatus.DENIED) {
                double frac = 0.05 + rnd.nextDouble() * 0.25;
                reserve = limit.multiply(BigDecimal.valueOf(frac)).setScale(0, java.math.RoundingMode.HALF_UP).setScale(2);
            }
            if (status == ClaimStatus.SETTLED || status == ClaimStatus.CLOSED) paid = reserve;
            else if (status == ClaimStatus.APPROVED) paid = reserve.multiply(BigDecimal.valueOf(rnd.nextInt(3) * 0.3)).setScale(0, java.math.RoundingMode.HALF_UP).setScale(2);
            c.setReserveAmount(reserve);
            c.setPaidAmount(paid);
            claims.save(c);

            List<ClaimEvent> evs = new ArrayList<>();
            ClaimEvent created = ClaimEvent.of(c, EventType.CREATED, "Claim registered", "system");
            created.setCreatedAt(reported);
            evs.add(created);
            if (status != ClaimStatus.NEW) {
                ClaimEvent st = ClaimEvent.statusChange(c, ClaimStatus.NEW, status == ClaimStatus.DENIED ? ClaimStatus.DENIED : ClaimStatus.UNDER_REVIEW,
                        null, adj.get(i % adj.size()).getName());
                st.setCreatedAt(reported.plus(Duration.ofHours(3)));
                evs.add(st);
            }
            events.saveAll(evs);
        }
    }
}
