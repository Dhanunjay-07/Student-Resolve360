package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.repository.DepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Safely maps AI-recommended department names to actual active departments in the database
 * using deterministic normalization and unambiguous token matching.
 */
@Service
public class DepartmentMatchingService {

    public record MatchResult(Optional<Department> department, String explanation) {
    }

    private static final Set<String> GENERIC_ORG_WORDS = Set.of(
            "department", "dept", "cell", "office", "desk", "unit", "division",
            "section", "wing", "center", "centre", "team",
            "branch", "services", "service", "support", "portal",
            "management", "and", "of", "the", "for", "to", "in"
    );

    private static final Map<String, String> TOKEN_SYNONYMS = Map.ofEntries(
            Map.entry("exam", "examination"),
            Map.entry("exams", "examination"),
            Map.entry("examination", "examination"),
            Map.entry("examinations", "examination"),
            Map.entry("hallticket", "examination"),
            Map.entry("marksheet", "examination"),
            Map.entry("marksheets", "examination"),
            Map.entry("result", "examination"),
            Map.entry("results", "examination"),
            Map.entry("transcript", "records"),
            Map.entry("transcripts", "records"),
            Map.entry("record", "records"),
            Map.entry("records", "records"),
            Map.entry("registrar", "records"),
            Map.entry("acad", "academic"),
            Map.entry("academic", "academic"),
            Map.entry("academics", "academic"),
            Map.entry("course", "academic"),
            Map.entry("curriculum", "academic"),
            Map.entry("timetable", "academic"),
            Map.entry("it", "technical"),
            Map.entry("tech", "technical"),
            Map.entry("technical", "technical"),
            Map.entry("computing", "technical"),
            Map.entry("network", "technical"),
            Map.entry("wifi", "technical"),
            Map.entry("fin", "finance"),
            Map.entry("fee", "finance"),
            Map.entry("fees", "finance"),
            Map.entry("tuition", "finance"),
            Map.entry("refund", "finance"),
            Map.entry("refunds", "finance"),
            Map.entry("account", "finance"),
            Map.entry("accounts", "finance"),
            Map.entry("finance", "finance"),
            Map.entry("billing", "finance"),
            Map.entry("hostel", "hostel"),
            Map.entry("hostels", "hostel"),
            Map.entry("housing", "hostel"),
            Map.entry("accommodation", "hostel"),
            Map.entry("dorm", "hostel"),
            Map.entry("mess", "hostel"),
            Map.entry("scholarship", "scholarship"),
            Map.entry("scholarships", "scholarship"),
            Map.entry("aid", "scholarship"),
            Map.entry("infrastructure", "infrastructure"),
            Map.entry("facility", "infrastructure"),
            Map.entry("facilities", "infrastructure"),
            Map.entry("maintenance", "infrastructure"),
            Map.entry("sw", "welfare"),
            Map.entry("welfare", "welfare"),
            Map.entry("grievance", "welfare"),
            Map.entry("grievances", "welfare"),
            Map.entry("counseling", "welfare"),
            Map.entry("counselling", "welfare"),
            Map.entry("admin", "administration"),
            Map.entry("administration", "administration"),
            Map.entry("certificate", "administration"),
            Map.entry("certificates", "administration"),
            Map.entry("documentation", "administration"),
            Map.entry("lib", "library"),
            Map.entry("library", "library"),
            Map.entry("libraries", "library"),
            Map.entry("book", "library"),
            Map.entry("books", "library"),
            Map.entry("plac", "placement"),
            Map.entry("placement", "placement"),
            Map.entry("placements", "placement"),
            Map.entry("career", "career"),
            Map.entry("recruitment", "placement"),
            Map.entry("trans", "transportation"),
            Map.entry("transport", "transportation"),
            Map.entry("transportation", "transportation"),
            Map.entry("bus", "transportation"),
            Map.entry("admission", "admissions"),
            Map.entry("admissions", "admissions")
    );

    private final DepartmentRepository departmentRepository;

    public DepartmentMatchingService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public MatchResult matchActiveDepartment(String suggestedDepartment) {
        List<Department> activeDepartments = departmentRepository.findByActiveTrue();
        if (activeDepartments.isEmpty()) {
            return new MatchResult(
                    Optional.empty(),
                    "No active departments exist in the database; request retained as Unassigned."
            );
        }

        if (!StringUtils.hasText(suggestedDepartment)) {
            return new MatchResult(
                    Optional.empty(),
                    "AI did not provide a department recommendation; request retained as Unassigned."
            );
        }

        String rawSuggestion = suggestedDepartment.trim();

        // Tier 1: exact case-insensitive match on department name or code
        for (Department dept : activeDepartments) {
            if (dept.getDepartmentName() != null && dept.getDepartmentName().trim().equalsIgnoreCase(rawSuggestion)) {
                return new MatchResult(Optional.of(dept),
                        "Matched active department \"" + dept.getDepartmentName() + "\" exactly.");
            }
            if (dept.getCode() != null && dept.getCode().trim().equalsIgnoreCase(rawSuggestion)) {
                return new MatchResult(Optional.of(dept),
                        "Matched active department \"" + dept.getDepartmentName() + "\" by code \"" + dept.getCode() + "\".");
            }
        }

        // Tier 2: normalized core form (e.g., "Examination Department" <-> "Examination Cell")
        String suggestionCore = coreCanonicalForm(rawSuggestion);
        if (StringUtils.hasText(suggestionCore)) {
            List<Department> coreMatches = new ArrayList<>();
            for (Department dept : activeDepartments) {
                if (suggestionCore.equals(coreCanonicalForm(dept.getDepartmentName()))) {
                    coreMatches.add(dept);
                }
            }
            if (coreMatches.size() == 1) {
                Department matched = coreMatches.get(0);
                return new MatchResult(Optional.of(matched),
                        "Matched active department \"" + matched.getDepartmentName()
                                + "\" from AI recommendation \"" + rawSuggestion + "\".");
            }
        }

        // Tier 3: unambiguous domain-token overlap against active department name/code/description
        Set<String> suggestionTokens = domainTokens(rawSuggestion);
        if (!suggestionTokens.isEmpty()) {
            int bestScore = 0;
            List<Department> bestMatches = new ArrayList<>();

            for (Department dept : activeDepartments) {
                Set<String> deptTokens = domainTokens(dept.getDepartmentName());
                if (StringUtils.hasText(dept.getCode())) {
                    deptTokens.addAll(domainTokens(dept.getCode()));
                }
                int overlap = countOverlap(suggestionTokens, deptTokens);
                if (overlap > bestScore) {
                    bestScore = overlap;
                    bestMatches.clear();
                    bestMatches.add(dept);
                } else if (overlap > 0 && overlap == bestScore) {
                    bestMatches.add(dept);
                }
            }

            if (bestScore > 0 && bestMatches.size() == 1) {
                Department matched = bestMatches.get(0);
                return new MatchResult(Optional.of(matched),
                        "Matched active department \"" + matched.getDepartmentName()
                                + "\" from AI recommendation \"" + rawSuggestion + "\".");
            }
            if (bestMatches.size() > 1) {
                String names = bestMatches.stream()
                        .map(Department::getDepartmentName)
                        .collect(Collectors.joining(", "));
                return new MatchResult(
                        Optional.empty(),
                        "AI suggested \"" + rawSuggestion + "\", which matched multiple active departments ("
                                + names + "); retained as Unassigned to avoid misrouting."
                );
            }
        }

        String availableNames = activeDepartments.stream()
                .map(Department::getDepartmentName)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(", "));
        return new MatchResult(
                Optional.empty(),
                "AI suggested \"" + rawSuggestion + "\", which did not match any active department ("
                        + availableNames + "); retained as Unassigned."
        );
    }

    static String coreCanonicalForm(String value) {
        return String.join(" ", domainTokens(value));
    }

    static Set<String> domainTokens(String value) {
        if (!StringUtils.hasText(value)) {
            return Set.of();
        }
        String normalized = value.toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("[^a-z0-9\\s]", " ")
                .trim();
        if (normalized.isEmpty()) {
            return Set.of();
        }
        return Arrays.stream(normalized.split("\\s+"))
                .filter(token -> !token.isEmpty() && !GENERIC_ORG_WORDS.contains(token))
                .map(token -> TOKEN_SYNONYMS.getOrDefault(token, token))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private int countOverlap(Set<String> left, Set<String> right) {
        int count = 0;
        for (String token : left) {
            if (right.contains(token)) {
                count++;
            }
        }
        return count;
    }
}
