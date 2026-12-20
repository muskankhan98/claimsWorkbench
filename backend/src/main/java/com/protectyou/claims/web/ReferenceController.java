package com.protectyou.claims.web;

import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.repository.AdjusterRepository;
import com.protectyou.claims.repository.RepairerRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReferenceController {

    private final AdjusterRepository adjusters;
    private final RepairerRepository repairers;

    public ReferenceController(AdjusterRepository adjusters, RepairerRepository repairers) {
        this.adjusters = adjusters;
        this.repairers = repairers;
    }

    @GetMapping("/adjusters")
    public List<AdjusterView> adjusters() {
        return adjusters.findAll().stream().map(a -> new AdjusterView(a.getId(), a.getName(), a.getEmail())).toList();
    }

    @GetMapping("/repairers")
    public List<RepairerView> repairers(@RequestParam(required = false) String market) {
        return repairers.findAll().stream()
                .filter(r -> market == null || market.isBlank() || r.getMarket().equalsIgnoreCase(market))
                .map(r -> new RepairerView(r.getId(), r.getName(), r.getMarket()))
                .toList();
    }
}
