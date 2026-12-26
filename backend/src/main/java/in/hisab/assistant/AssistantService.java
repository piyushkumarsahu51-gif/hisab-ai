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

    private static final Pattern DETAILS = Pattern.compile(
            "(?i)\\b(details?|hisab|hisaab|statement)\\b");

    private static final Pattern EVERYTHING = Pattern.compile(
            "(?i)\\b(sab|sabhi|sara|saara|sari|saari|all)\\b");
    private static final Pattern SAME_PARTY = Pattern.compile(
            "(?i)\\b(uska|uski|uske|unka|unki|unke|iska|iski|iske|inka|inki|inke)\\b");

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger(AssistantService.class);

    private final AiParser ai;
    private final PartyService parties;

    private final QuestionAnswerer answerer;

    AssistantService(AiParser ai, PartyService parties, QuestionAnswerer answerer) {
        this.answerer = answerer;
        this.ai = ai;
        this.parties = parties;
    }

    Proposal propose(String text, UUID lastPartyId) {
        Parsed p;
        String calculation = null;
        try {
            // Simple sentences never reach the model, so they are fast and work without it
            List<String> names = parties.list().stream().map(PartyView::name).toList();
            var calculated = RuleParser.calculated(text, names);
            if (calculated.isPresent()) {
                calculation = calculated.get().calculation();
            }
            p = calculated.map(RuleParser.Calculated::parsed)
                    .or(() -> RuleParser.parse(text, names))
                    .orElseGet(() -> {
                        LOG.info("Asking the AI model");
                        long start = System.currentTimeMillis();
                        Parsed answer = ai.parse(text);
                        LOG.info("AI model answered in {} ms", System.currentTimeMillis() - start);
                        return answer;
                    });
        } catch (RuntimeException e) {
            LOG.error("Could not understand a sentence. Is Ollama running?", e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI is not available", e);
        }
        List<String> warnings = new ArrayList<>();
        boolean wantsDetails = p.amount() == null && DETAILS.matcher(text).find();
        if (wantsDetails || "QUESTION".equals(p.intent())) {
            // "sab details" means every record, unless it says "uski" and so on
            boolean everyone = wantsDetails && EVERYTHING.matcher(text).find()
                    && !SAME_PARTY.matcher(text).find();
            return answer(p, wantsDetails, everyone ? null : lastPartyId, warnings);
        }

        BigDecimal amount = p.amount();
        if (calculation != null) {
            warnings.add(calculation + ". Please check.");
        } else if (amount != null) {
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
            String name = QuestionAnswerer.cleanName(p.party());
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

    private Proposal answer(Parsed p, boolean wantsDetails, UUID lastPartyId,
                            List<String> warnings) {
        String type = wantsDetails ? "DETAILS" : p.queryType();
        String name = p.party() == null || p.party().isBlank()
                ? null : QuestionAnswerer.cleanName(p.party());
        // A follow-up such as "sab details dedo" means the party we were just discussing
        boolean followUp = "DETAILS".equals(type)
                || ("TOTAL".equals(type) && p.entryType() == null);
        if (name == null && followUp && lastPartyId != null) {
            name = parties.list().stream().filter(x -> x.id().equals(lastPartyId))
                    .map(PartyView::name).findFirst().orElse(null);
        }
        String reply = answerer.answer(new Parsed("QUESTION", p.entryType(), name,
                null, null, type, p.period()));

        UUID partyId = null;
        if (name != null) {
            String wanted = name.toLowerCase();
            var matches = parties.list().stream()
                    .filter(x -> x.name().toLowerCase().contains(wanted)).toList();
            partyId = matches.size() == 1 ? matches.get(0).id() : null;
        }
        return new Proposal("QUESTION", null, partyId, null, null, null, null, warnings, reply);
    }
}
