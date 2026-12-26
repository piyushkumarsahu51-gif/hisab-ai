package in.hisab.assistant;

import in.hisab.party.PartyService;
import in.hisab.party.PartyView;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class AssistantService {
    private static final Pattern OTHER_DATE = Pattern.compile(
            "(?i)\\b(tarikh|tareekh|pichhle|pichle|hafte|mahine|january|february|march|april|"
            + "june|july|august|september|october|november|december)\\b");

    private final AiParser ai;
    private final PartyService parties;

    private final QuestionAnswerer answerer;

    AssistantService(AiParser ai, PartyService parties, QuestionAnswerer answerer) {
        this.answerer = answerer;
        this.ai = ai;
        this.parties = parties;
    }

    Proposal propose(String text) {
        Parsed p;
        try {
            p = ai.parse(text);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI is not available", e);
        }
        List<String> warnings = new ArrayList<>();
        if ("QUESTION".equals(p.intent())) {
            return new Proposal(p.intent(), null, null, null, null, null, null,
                    warnings, answerer.answer(p));
        }

        BigDecimal amount = p.amount();
        if (amount != null) {
            var checked = NumberWords.amount(text);
            if (checked.isEmpty()) {
                warnings.add("Please check the amount.");
            } else if (checked.get().compareTo(amount) != 0) {
                warnings.add("AI read " + amount.toPlainString() + " but the words say "
                        + checked.get().toPlainString() + ". Please check.");
                amount = checked.get();
            }
        }

        LocalDate date = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        String lower = text.toLowerCase();
        if (lower.matches("(?s).*\\bparso\\b.*")) {
            date = date.minusDays(2);
            warnings.add("Please check the date.");
        } else if (lower.matches("(?s).*\\bkal\\b.*")) {
            date = date.minusDays(1);
            warnings.add("Read \"kal\" as yesterday. Please check the date.");
        } else if (OTHER_DATE.matcher(text).find()) {
            warnings.add("Please set the correct date.");
        }

        UUID partyId = null;
        String newName = null;
        if (p.party() != null && !p.party().isBlank()) {
            String name = p.party().strip();
            List<PartyView> all = parties.list();
            var exact = all.stream().filter(x -> x.name().equalsIgnoreCase(name)).findFirst();
            var close = all.stream().filter(x -> x.name().toLowerCase().contains(name.toLowerCase())
                    || name.toLowerCase().contains(x.name().toLowerCase())).toList();
            if (exact.isPresent()) {
                partyId = exact.get().id();
            } else if (close.size() == 1) {
                partyId = close.get(0).id();
                warnings.add("Matched \"" + name + "\" to " + close.get(0).name() + ". Please check.");
            } else {
                newName = name;
                warnings.add(close.isEmpty() ? "New party. Press Add to create it."
                        : "Several parties match. Choose one.");
            }
        }
        return new Proposal(p.intent(), p.entryType(), partyId, newName,
                amount, p.paymentMode(), date, warnings, null);
    }
}
