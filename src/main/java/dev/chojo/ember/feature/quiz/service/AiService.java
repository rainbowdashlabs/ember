/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.MessageCreateParams;
import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.Part;
import com.openai.client.OpenAIClient;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionMessage;
import dev.chojo.ember.feature.quiz.entity.AiConnection;
import dev.chojo.ember.feature.quiz.entity.AiDifficulty;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.StationAiProvider;
import dev.chojo.ember.feature.quiz.repository.AiProviderRepository;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Generates quiz questions and wrong answers through the AI vendor a station configured.
 *
 * <p>Every vendor client is built for one call and closed when the call ends, whether it
 * succeeded or not: each owns a connection pool and dispatcher threads that would otherwise
 * outlive the request.
 */
@Singleton
public class AiService {
    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final ConcurrentHashMap<String, String> PROMPT_CACHE = new ConcurrentHashMap<>();
    private static final Pattern LEVEL_NUMBER = Pattern.compile("\\b\\d{1,2}\\b");
    private static final Path PROMPTS_DIR = Path.of("templates", "ai-prompts");

    private final AiProviderRepository providerRepository;
    private final AiClientFactory clients;
    private final AiCredentialService credentials;

    @Inject
    public AiService(
            AiProviderRepository providerRepository, AiClientFactory clients, AiCredentialService credentials) {
        this.providerRepository = providerRepository;
        this.clients = clients;
        this.credentials = credentials;
    }

    /**
     * Whether a model the vendor lists can hold a chat. OpenAI lists everything it serves, so only
     * its known chat families are offered; another vendor speaking its API lists its chat models
     * under names of its own, so there only what is clearly not one is left out.
     */
    private static boolean isChatModel(AiVendor vendor, String id) {
        if (id.contains("embed")
                || id.contains("ocr")
                || id.contains("transcribe")
                || id.contains("whisper")
                || id.contains("tts")
                || id.contains("dall-e")
                || id.contains("davinci")
                || id.contains("babbage")
                || id.contains("moderation")
                || id.contains("search")
                || id.contains("similarity")
                || id.contains("code-")
                || id.contains("text-")
                || id.contains("instruct")
                || id.contains(":ft-")) {
            return false;
        }
        if (vendor != AiVendor.OPENAI) return true;
        return id.startsWith("gpt-4")
                || id.startsWith("gpt-3.5")
                || id.startsWith("o1")
                || id.startsWith("o3")
                || id.startsWith("o4")
                || id.startsWith("chatgpt");
    }

    public List<StationAiProvider> getProviders(int stationId) {
        return providerRepository.findByStation(stationId);
    }

    public void saveProvider(int stationId, AiVendor provider, String apiKey, @Nullable String model) {
        credentials.saveStationKey(stationId, provider, apiKey, model);
        log.info("Saved AI provider {} (model {}) for station {}", provider, model, stationId);
    }

    public void deleteProvider(int stationId, AiVendor provider) {
        providerRepository.delete(stationId, provider);
        log.info("Deleted AI provider {} for station {}", provider, stationId);
    }

    public String getPrompt(int stationId) {
        return providerRepository.getPrompt(stationId).orElse(getDefaultPrompt());
    }

    public void setPrompt(int stationId, String prompt) {
        providerRepository.setPrompt(stationId, prompt);
        log.info("Updated AI prompt for station {}", stationId);
    }

    public String getDefaultPrompt() {
        return loadPromptFile("default_user_prompt", "de");
    }

    /**
     * Opens a conversation that produces one question per turn, the first of them at the given level.
     *
     * <p>The first user message carries the station's instructions and every existing title, so
     * the model has the whole context from the start and each later turn only asks for one more.
     *
     * @param firstLevel the level the first question is written at, from {@link #levelRequest}; none leaves it to
     *                   the catalog's difficulty
     * @throws IllegalArgumentException when no API key is available
     */
    public ChatSession createQuestionSession(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            QuizQuestionType quizQuestionType,
            GenerationShape shape,
            @Nullable String userPrompt,
            @Nullable String locale,
            @Nullable AiCatalogContext catalog,
            @Nullable String categoryName,
            @Nullable String categoryDescription,
            List<String> existingTitles,
            @Nullable String firstLevel) {
        var connection = requireConnection(stationId, accountId, vendor, model);
        String effectiveLocale = localeOf(catalog, locale);

        String systemPrompt = typePrompt(quizQuestionType, shape, effectiveLocale)
                + difficultyOf(catalog, effectiveLocale)
                + loadPromptFile("no_repeats", effectiveLocale).stripTrailing();

        var session = new ChatSession(vendor, connection.apiKey(), connection.model(), systemPrompt);

        var context = new StringBuilder();
        String effectiveUserPrompt = (userPrompt != null && !userPrompt.isBlank()) ? userPrompt : getPrompt(stationId);
        context.append(effectiveUserPrompt);
        context.append(catalogLines(catalog));
        if (categoryName != null && !categoryName.isBlank()) {
            context.append("\n\nKategorie: ").append(categoryName);
            if (categoryDescription != null && !categoryDescription.isBlank()) {
                context.append("\nBeschreibung: ").append(categoryDescription);
            }
        }
        if (!existingTitles.isEmpty()) {
            context.append("\n\nBereits existierende Fragen (NICHT wiederholen):\n");
            for (var title : existingTitles) {
                context.append("- ").append(title).append("\n");
            }
        }
        context.append("\n\nErstelle genau 1 neue, einzigartige Frage.");
        if (firstLevel != null) context.append("\n").append(firstLevel);
        session.addUserMessage(context.toString());

        return session;
    }

    /**
     * Runs one turn of the conversation and, when it produced a usable question, queues the request for the next
     * one at the given level.
     *
     * @param nextLevel the level the next question is written at, from {@link #levelRequest}; none leaves it to the
     *                  catalog's difficulty
     */
    public List<GeneratedQuestion> generateNextQuestion(
            ChatSession session, QuizQuestionType quizQuestionType, @Nullable String nextLevel) {
        try {
            String text = chatWithSession(session);
            session.addAssistantMessage(text);
            var parsed = parseAndValidate(text, quizQuestionType);
            if (!parsed.isEmpty()) {
                session.addUserMessage("Erstelle eine weitere einzigartige Frage. Wiederhole keine der bisherigen."
                        + (nextLevel == null ? "" : "\n" + nextLevel));
            }
            return parsed;
        } catch (Exception e) {
            log.warn("Session-based generation failed: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Rewrites a question as a question of another type, keeping what it asks and what is right about it.
     *
     * @param question the existing question, written out as text with its type and answers
     * @param target   the type to write it as
     * @param catalog  the catalog the question belongs to, whose language the prompts are written in
     * @return the rewritten question
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider answered nothing that fits the target type
     */
    public GeneratedQuestion convertQuestion(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            QuizQuestionType target,
            @Nullable AiCatalogContext catalog) {
        String effectiveLocale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("convert", effectiveLocale) + typePrompt(target, effectiveLocale);
        String userMessage = getPrompt(stationId) + catalogLines(catalog) + "\n\n" + question;
        return writeOne(stationId, accountId, vendor, model, systemPrompt, userMessage, target, "conversion");
    }

    /**
     * Writes a question again as the same type, keeping its meaning: the wording of the question and its answers
     * may change, what is asked and what is right stays, unless a correction says otherwise.
     *
     * @param question   the existing question, written out as text with its type and answers
     * @param type       the question's type, which the rewrite keeps
     * @param shape      the parts the rewrite is built of, completed for the type
     * @param correction what a person wants corrected, or {@code null}
     * @param catalog    the catalog the question belongs to
     * @param level      the level to write it at, from {@link #levelRequest}; none leaves it to the catalog's range
     * @return the rewritten question
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider answered nothing that fits the type
     */
    public GeneratedQuestion regenerateQuestion(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            QuizQuestionType type,
            GenerationShape shape,
            @Nullable String correction,
            @Nullable AiCatalogContext catalog,
            @Nullable String level) {
        String locale = localeOf(catalog, null);
        String systemPrompt =
                loadPromptFile("regenerate", locale) + typePrompt(type, shape, locale) + difficultyOf(catalog, locale);
        var userMessage = new StringBuilder(getPrompt(stationId))
                .append(catalogLines(catalog))
                .append("\n\n")
                .append(question);
        if (correction != null && !correction.isBlank()) {
            userMessage
                    .append("\n\n")
                    .append("en".equals(locale) ? "Correction: " : "Korrektur: ")
                    .append(correction.strip());
        }
        if (level != null) userMessage.append("\n\n").append(level);
        return writeOne(
                stationId, accountId, vendor, model, systemPrompt, userMessage.toString(), type, "regeneration");
    }

    /**
     * Asks the provider for exactly one question of a type and reads it.
     *
     * @param purpose what the question is written for, named in the log and the failure
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider failed or answered nothing that fits the type
     */
    private GeneratedQuestion writeOne(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String systemPrompt,
            String userMessage,
            QuizQuestionType type,
            String purpose) {
        String answer = askOnce(stationId, accountId, vendor, model, systemPrompt, userMessage, purpose);
        List<GeneratedQuestion> parsed;
        try {
            parsed = parseAndValidate(answer, type);
        } catch (Exception e) {
            log.warn("AI {} answered nothing readable for provider {}: {}", purpose, vendor, e.getMessage());
            throw new IllegalStateException("AI " + purpose + " failed: " + e.getMessage(), e);
        }
        if (parsed.isEmpty()) throw new IllegalStateException("The AI answered no question of the type asked for");
        return parsed.getFirst();
    }

    /**
     * Asks the provider once and hands back its answer as text.
     *
     * @param purpose what is asked for, named in the log and the failure
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider failed
     */
    private String askOnce(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String systemPrompt,
            String userMessage,
            String purpose) {
        var connection = requireConnection(stationId, accountId, vendor, model);
        try {
            return chat(vendor, connection.apiKey(), connection.model(), systemPrompt, userMessage);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AI {} failed for provider {}: {}", purpose, vendor, e.getMessage());
            throw new IllegalStateException("AI " + purpose + " failed: " + e.getMessage(), e);
        }
    }

    /**
     * Checks a question for flaws without changing it: unclear wording, several right answers, factual errors, an
     * answer the wording gives away, a level far off the catalog's, or anything else that makes it misleading.
     *
     * @param question the question, written out as text with its type and answers
     * @param catalog  the catalog it belongs to, whose difficulty the level is measured against
     * @return the flaws found, none for a good question
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider failed or answered nothing readable
     */
    public List<QuizFinding> checkQuestion(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            @Nullable AiCatalogContext catalog) {
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("check", locale) + difficultyOf(catalog, locale);
        String userMessage = getPrompt(stationId) + catalogLines(catalog) + "\n\n" + question;
        String answer = askOnce(stationId, accountId, vendor, model, systemPrompt, userMessage, "check");
        try {
            return parseFindings(answer);
        } catch (Exception e) {
            log.warn("AI check answered nothing readable for provider {}: {}", vendor, e.getMessage());
            throw new IllegalStateException("AI check failed: " + e.getMessage(), e);
        }
    }

    /**
     * Proposes points for a member's answer to a question the grader cannot grade. The proposal counts only once a
     * person takes it; the member's name never reaches the AI.
     *
     * @param question  the question, written out as text with its sample answers
     * @param maxPoints the most the answer can earn
     * @param step      the step the points move in
     * @param answer    the member's answer
     * @param catalog   the catalog the question belongs to, whose language and difficulty the grading follows
     * @return the proposal, its points on the step and inside 0 to the most the answer can earn
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider failed or answered nothing readable
     */
    public AiGrade gradeAnswer(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            double maxPoints,
            double step,
            String answer,
            @Nullable AiCatalogContext catalog) {
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("grade", locale) + difficultyOf(catalog, locale);
        String userMessage = catalogLines(catalog).strip()
                + "\n\n" + question
                + "\n\nMax: " + maxPoints
                + "\nStep: " + step
                + "\n\nAnswer:\n" + answer;
        String reply = askOnce(stationId, accountId, vendor, model, systemPrompt, userMessage.strip(), "grading");
        try {
            return parseGrade(reply, maxPoints, step);
        } catch (RuntimeException e) {
            log.warn("AI grading answered nothing readable for provider {}: {}", vendor, e.getMessage());
            throw new IllegalStateException("AI grading failed: " + e.getMessage(), e);
        }
    }

    /** Reads a grading proposal and puts its points on the step, inside 0 to the most the answer can earn. */
    static AiGrade parseGrade(String reply, double maxPoints, double step) {
        var node = Json.MAPPER.readTree(withoutFence(reply));
        if (!node.has("points")) throw new IllegalStateException("The AI answered no points");
        double raw = node.path("points").asDouble();
        double stepped = step > 0 ? Math.round(raw / step) * step : raw;
        return new AiGrade(
                Math.clamp(stepped, 0, maxPoints),
                node.path("reason").asString("").strip(),
                node.path("beyondSamples").asBoolean(false));
    }

    /**
     * @param points        the proposed points
     * @param reason        one sentence on why
     * @param beyondSamples whether the answer is right in substance but not among the sample answers
     */
    public record AiGrade(double points, String reason, boolean beyondSamples) {}

    /**
     * Has the AI judge each part of an answer on its own: the words in the gaps of a gap text, or the lines of an
     * enumeration.
     *
     * @param question the question, written out as text with its solution
     * @param parts    the parts of the answer in order, an empty one for a gap left open
     * @param catalog  the catalog the question belongs to, whose language the prompt follows
     * @return a verdict per part, as many as there are parts, and one sentence on why
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider answered nothing readable
     */
    public AiPartsGrade gradeParts(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            List<String> parts,
            @Nullable AiCatalogContext catalog) {
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("grade_parts", locale) + difficultyOf(catalog, locale);
        var userMessage = new StringBuilder(catalogLines(catalog).strip())
                .append("\n\n")
                .append(question)
                .append("\n\n")
                .append("en".equals(locale) ? "Parts:" : "Teile:");
        for (int i = 0; i < parts.size(); i++) {
            userMessage.append("\n").append(i + 1).append(". ").append(parts.get(i));
        }
        String reply = askOnce(
                stationId,
                accountId,
                vendor,
                model,
                systemPrompt,
                userMessage.toString().strip(),
                "grading");
        try {
            return parseParts(reply, parts.size());
        } catch (RuntimeException e) {
            log.warn("AI grading by parts answered nothing readable for provider {}: {}", vendor, e.getMessage());
            throw new IllegalStateException("AI grading failed: " + e.getMessage(), e);
        }
    }

    /** Reads a verdict per part; a part the AI left out counts as wrong, one too many is dropped. */
    static AiPartsGrade parseParts(String reply, int count) {
        var node = Json.MAPPER.readTree(withoutFence(reply));
        var given = node.path("parts");
        if (!given.isArray()) throw new IllegalStateException("The AI answered no parts");
        var parts = new ArrayList<Boolean>();
        for (int i = 0; i < count; i++)
            parts.add(i < given.size() && given.get(i).asBoolean(false));
        return new AiPartsGrade(parts, node.path("reason").asString("").strip());
    }

    /**
     * @param parts  whether each part is right, in the order of the parts
     * @param reason one sentence on why
     */
    public record AiPartsGrade(List<Boolean> parts, String reason) {}

    /**
     * Writes why the answer of a question is right, to be shown once it is answered.
     *
     * @param question the question, written out as text with its type and answers
     * @param catalog  the catalog it belongs to, whose language and difficulty the explanation follows
     * @return the explanation, never blank
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider failed or answered nothing
     */
    public String draftExplanation(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            @Nullable AiCatalogContext catalog) {
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("explanation", locale) + difficultyOf(catalog, locale);
        String userMessage = catalogLines(catalog).strip() + "\n\n" + question;
        String answer = withoutFence(
                        askOnce(stationId, accountId, vendor, model, systemPrompt, userMessage.strip(), "explanation"))
                .strip();
        if (answer.isEmpty()) throw new IllegalStateException("The AI answered no explanation");
        return answer;
    }

    /**
     * Rates how hard a question is on the scale of 1 to 10, handing the AI the whole scale, since it has to pick one.
     *
     * @param question the question, written out as text with its type and answers
     * @param catalog  the catalog it belongs to, whose language the prompts are written in
     * @return the level the AI picked
     * @throws IllegalArgumentException when no API key is available
     * @throws IllegalStateException    when the provider failed or answered no level of the scale
     */
    public int rateDifficulty(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            @Nullable AiCatalogContext catalog) {
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("rate_difficulty", locale).replace("{scale}", scale(locale));
        String userMessage = catalogLines(catalog).strip() + "\n\n" + question;
        String answer = askOnce(stationId, accountId, vendor, model, systemPrompt, userMessage.strip(), "rating");
        return parseLevel(answer);
    }

    /**
     * The whole scale as the rating prompt shows it, one numbered line per level, built from the same descriptions
     * the other prompts name a single level by.
     */
    String scale(String locale) {
        var levels = loadPromptFile("difficulty", locale).strip().lines().toList();
        var scale = new StringBuilder();
        for (int i = 0; i < levels.size(); i++) {
            String line = levels.get(i);
            int label = line.indexOf(": ");
            scale.append(i + 1)
                    .append(": ")
                    .append(label < 0 ? line : line.substring(label + 2))
                    .append('\n');
        }
        return scale.toString().strip();
    }

    /** The first number in the answer, refused when it lies outside the scale. */
    static int parseLevel(String answer) {
        var matcher = LEVEL_NUMBER.matcher(answer);
        if (!matcher.find()) throw new IllegalStateException("The AI answered no level");
        int level = Integer.parseInt(matcher.group());
        if (level < AiDifficulty.LOWEST || level > AiDifficulty.HIGHEST) {
            throw new IllegalStateException("The AI answered a level outside the scale: " + level);
        }
        return level;
    }

    /** Reads the findings of a check; an unknown kind counts as another flaw, a finding without text is dropped. */
    static List<QuizFinding> parseFindings(String text) {
        var array = Json.MAPPER.readTree(withoutFence(text));
        if (!array.isArray()) throw new IllegalStateException("AI did not return a JSON array");
        var findings = new ArrayList<QuizFinding>();
        for (var item : array) {
            String found = item.path("text").asString("").strip();
            if (found.isEmpty()) continue;
            findings.add(new QuizFinding(QuizFinding.Kind.of(item.path("kind").asString("")), found));
        }
        return findings;
    }

    private static String withoutFence(String text) {
        String trimmed = text.trim();
        if (!trimmed.startsWith("```")) return trimmed;
        int start = trimmed.indexOf('\n') + 1;
        int end = trimmed.lastIndexOf("```");
        return end > start ? trimmed.substring(start, end).trim() : trimmed;
    }

    /**
     * Generates entries for the distractor side of a matching question that pair with nothing. Entries the
     * question already has on that side are dropped from the answer.
     *
     * @throws IllegalArgumentException when no API key is available
     */
    public List<String> connectDistractors(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String title,
            QuestionConfig.Connect connect,
            int count,
            @Nullable AiCatalogContext catalog) {
        boolean left = connect.sideOrDefault() == QuestionConfig.Connect.Side.LEFT;
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("connect_distractors", locale)
                        .replace("{count}", String.valueOf(count))
                        .replace("{side}", sideName(left, locale))
                + loadPromptFile("distractor_rules", locale)
                + difficultyOf(catalog, locale);
        var message = new StringBuilder(getPrompt(stationId))
                .append(catalogLines(catalog))
                .append("\n\nFrage: ")
                .append(title)
                .append("\nPaare:");
        Objects.requireNonNullElse(connect.pairs(), List.<QuestionConfig.Connect.Pair>of())
                .forEach(pair ->
                        message.append("\n- ").append(pair.left()).append(" → ").append(pair.right()));
        message.append("\nVorhandene Einträge der ")
                .append(left ? "linken" : "rechten")
                .append(" Seite: ")
                .append(String.join("; ", left ? connect.leftEntries() : connect.rightEntries()));
        var lines = suggestLines(stationId, accountId, vendor, model, systemPrompt, message.toString());
        var extended = connect.withDistractors(
                Stream.concat(connect.distractors().stream(), lines.stream()).toList());
        return extended.distractors().stream()
                .skip(connect.distractors().size())
                .limit(count)
                .toList();
    }

    /**
     * Generates wrong answers for a question.
     *
     * @throws IllegalArgumentException when no API key is available
     */
    public List<String> generate(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String question,
            String correctAnswer,
            int count,
            @Nullable AiCatalogContext catalog) {
        String locale = localeOf(catalog, null);
        String systemPrompt = loadPromptFile("wrong_answers", locale).replace("{count}", String.valueOf(count))
                + loadPromptFile("distractor_rules", locale)
                + difficultyOf(catalog, locale);
        String fullUserMessage = getPrompt(stationId)
                + catalogLines(catalog)
                + "\n\nFrage: "
                + question
                + "\nRichtige Antwort: "
                + correctAnswer;
        return suggestLines(stationId, accountId, vendor, model, systemPrompt, fullUserMessage).stream()
                .limit(count)
                .toList();
    }

    /**
     * Asks the AI once and reads its answer as one suggestion per non-blank line.
     *
     * @throws IllegalArgumentException when no API key is available
     */
    private List<String> suggestLines(
            int stationId,
            int accountId,
            AiVendor vendor,
            @Nullable String model,
            String systemPrompt,
            String userMessage) {
        var connection = requireConnection(stationId, accountId, vendor, model);
        try {
            return chat(vendor, connection.apiKey(), connection.model(), systemPrompt, userMessage)
                    .lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .toList();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("AI generation failed for provider {}", vendor, e);
            throw new RuntimeException("AI generation failed: " + e.getMessage());
        }
    }

    /**
     * Lists the chat models the key can use.
     *
     * <p>A key typed into the settings but not saved yet is tried as it is, so somebody can pick a
     * model before deciding to keep the key; without one the stored key is used.
     *
     * @throws IllegalArgumentException when no API key is available
     */
    public List<ModelInfo> fetchModels(int stationId, int accountId, AiVendor vendor, @Nullable String typedKey) {
        String apiKey = typedKey != null && !typedKey.isBlank() ? typedKey : storedKey(stationId, accountId, vendor);
        if (apiKey == null || apiKey.isBlank()) throw new IllegalArgumentException("No API key available");
        try {
            return switch (vendor.protocol()) {
                case OPENAI -> fetchOpenAiModels(vendor, apiKey);
                case GEMINI -> fetchGeminiModels(apiKey);
                case ANTHROPIC -> fetchClaudeModels(apiKey);
            };
        } catch (Exception e) {
            log.error("Failed to fetch models for provider {}", vendor, e);
            throw new RuntimeException("Failed to fetch models: " + e.getMessage());
        }
    }

    /** The prompt describing a question type with the parts the type is written with when nobody chose them. */
    public String typePrompt(QuizQuestionType type, String locale) {
        return typePrompt(type, GenerationShape.defaultsFor(type), locale);
    }

    /**
     * The prompt describing a question type, with the rules its parts set and the rules for wrong answers where the
     * type carries any, so that they are hard to tell from the right ones.
     *
     * @param shape the parts the question is built of, completed for the type
     */
    String typePrompt(QuizQuestionType type, GenerationShape shape, String locale) {
        String prompt = loadPromptFile(type.promptFile(), locale)
                .replace("{count}", "1")
                .replace("{shape}", shapeRules(type, shape, locale));
        return type.carriesWrongAnswers() ? prompt + loadPromptFile("distractor_rules", locale) : prompt;
    }

    /** The template of a rule: its exact form where the range holds one number and the language has one. */
    private static String exactOrRange(Map<String, String> templates, GenerationShape.Rule rule) {
        String exact = rule.min() == rule.max() ? templates.get(rule.part() + ".exact") : null;
        return exact != null ? exact : templates.getOrDefault(rule.part(), "");
    }

    /** The rules the parts of a question set, one line each, in the prompt's language. */
    String shapeRules(QuizQuestionType type, GenerationShape shape, String locale) {
        Map<String, String> templates = loadPromptFile("shape", locale)
                .lines()
                .filter(line -> line.contains("="))
                .collect(Collectors.toMap(
                        line -> line.substring(0, line.indexOf('=')).strip(),
                        line -> line.substring(line.indexOf('=') + 1).strip(),
                        (first, second) -> first));
        return shape.rulesFor(type).stream()
                .map(rule -> exactOrRange(templates, rule)
                        .replace("{min}", String.valueOf(rule.min()))
                        .replace("{max}", String.valueOf(rule.max())))
                .filter(line -> !line.isBlank())
                .map(line -> "- " + line)
                .collect(Collectors.joining("\n"));
    }

    /**
     * The lines telling the AI how hard the questions are meant to be: only the levels of the catalog's range, never
     * the scale around it, the one level alone when both bounds are equal. Empty when the catalog has no difficulty.
     */
    public String difficultyOf(@Nullable AiCatalogContext catalog, String locale) {
        var range = catalog == null ? DifficultyRange.ANY : catalog.difficulty();
        Integer min = range.min();
        Integer max = range.max();
        if (min == null || max == null) return "";
        String from = levelLine(min, locale);
        String to = levelLine(max, locale);
        if (from.isEmpty() || to.isEmpty()) return "";
        if (min.equals(max)) return "\n\n" + from;
        return "\n\n"
                + loadPromptFile("difficulty_range", locale)
                        .strip()
                        .replace("{from}", withoutLabel(from))
                        .replace("{to}", withoutLabel(to));
    }

    /**
     * The request to write one question at a level of the scale, in the language the session is written in: the
     * catalog's, or the request's without a catalog. Empty for a level off the scale.
     */
    public String levelRequest(int level, @Nullable AiCatalogContext catalog, @Nullable String requestLocale) {
        String locale = localeOf(catalog, requestLocale);
        String line = levelLine(level, locale);
        if (line.isEmpty()) return "";
        return loadPromptFile("question_level", locale).strip().replace("{level}", withoutLabel(line));
    }

    /** A line of the scale without its leading label, which the range prompt names itself. */
    private static String withoutLabel(String line) {
        return line.replaceFirst("^[^:]+:\\s*", "");
    }

    /** The line of the scale describing one level, empty for a level outside it. */
    String levelLine(int level, String locale) {
        var levels = loadPromptFile("difficulty", locale).lines().toList();
        return level < 1 || level > levels.size() ? "" : levels.get(level - 1);
    }

    /** The catalog's name and description as context for the user message, empty without a catalog. */
    static String catalogLines(@Nullable AiCatalogContext catalog) {
        if (catalog == null) return "";
        var lines = new StringBuilder("\n\nKatalog: ").append(catalog.name());
        if (!catalog.description().isBlank()) lines.append("\nBeschreibung: ").append(catalog.description());
        return lines.toString();
    }

    private static String localeOf(@Nullable AiCatalogContext catalog, @Nullable String fallback) {
        if (catalog != null) return catalog.locale();
        return fallback != null ? fallback : "de";
    }

    private static String sideName(boolean left, String locale) {
        if ("en".equals(locale)) return left ? "left" : "right";
        return left ? "linke" : "rechte";
    }

    /**
     * A prompt template from {@code templates/ai-prompts}, in the language asked for or in German where that
     * language has none.
     *
     * @param name the template's file name without its extension
     * @return the template, empty when there is none
     */
    public String promptTemplate(String name, String locale) {
        return loadPromptFile(name, locale);
    }

    private String loadPromptFile(String name, String locale) {
        return PROMPT_CACHE.computeIfAbsent(locale + "/" + name, _ -> {
            Path path = PROMPTS_DIR.resolve(locale).resolve(name + ".txt");
            try {
                if (Files.exists(path)) return Files.readString(path);
            } catch (IOException e) {
                log.warn("Prompt template {} could not be read, falling back to German", path, e);
            }
            Path fallback = PROMPTS_DIR.resolve("de").resolve(name + ".txt");
            try {
                if (Files.exists(fallback)) return Files.readString(fallback);
            } catch (IOException e) {
                log.warn("German fallback prompt template {} could not be read either", fallback, e);
            }
            log.warn("Prompt template not found: {}", path);
            return "";
        });
    }

    /**
     * The vendor, key and model a call by this caller is made with.
     *
     * @param model the model asked for, or none for the station's chosen one
     * @return the connection, or empty when neither the caller nor the station holds a key for the vendor
     */
    public Optional<AiConnection> connection(int stationId, int accountId, AiVendor vendor, @Nullable String model) {
        String apiKey = storedKey(stationId, accountId, vendor);
        if (apiKey == null || apiKey.isBlank()) return Optional.empty();
        return Optional.of(new AiConnection(vendor, apiKey, resolveModel(stationId, vendor, model)));
    }

    /**
     * The connection a call by this caller is made with.
     *
     * @throws IllegalArgumentException when neither the caller nor the station holds a key for the vendor
     */
    private AiConnection requireConnection(int stationId, int accountId, AiVendor vendor, @Nullable String model) {
        return connection(stationId, accountId, vendor, model)
                .orElseThrow(() -> new IllegalArgumentException("No API key available"));
    }

    /** The key a call is made with: the caller's own, then the station's. */
    private @Nullable String storedKey(int stationId, int accountId, AiVendor vendor) {
        return credentials
                .keyFor(accountId, vendor)
                .or(() -> credentials.stationKey(stationId, vendor))
                .orElse(null);
    }

    private String resolveModel(int stationId, AiVendor vendor, @Nullable String requestModel) {
        if (requestModel != null && !requestModel.isBlank()) return requestModel;
        return providerRepository
                .findByProvider(stationId, vendor)
                .map(StationAiProvider::model)
                .filter(m -> !m.isBlank())
                .orElse(vendor.defaultModel());
    }

    private String chat(AiVendor vendor, String apiKey, String model, String systemPrompt, String userMessage) {
        return switch (vendor.protocol()) {
            case OPENAI -> chatOpenAi(vendor, apiKey, model, systemPrompt, userMessage);
            case GEMINI -> chatGemini(apiKey, model, systemPrompt, userMessage);
            case ANTHROPIC -> chatClaude(apiKey, model, systemPrompt, userMessage);
        };
    }

    private String chatWithSession(ChatSession session) {
        return switch (session.vendor().protocol()) {
            case OPENAI -> chatOpenAiSession(session);
            case GEMINI -> chatGeminiSession(session);
            case ANTHROPIC -> chatClaudeSession(session);
        };
    }

    private String chatOpenAiSession(ChatSession session) {
        OpenAIClient client = clients.openAi(session.vendor(), session.apiKey());
        try {
            var builder = ChatCompletionCreateParams.builder()
                    .model(session.model())
                    .addSystemMessage(session.systemPrompt())
                    .temperature(0.8);
            for (var msg : session.messages()) {
                if ("user".equals(msg.role())) builder.addUserMessage(msg.content());
                else if ("assistant".equals(msg.role())) builder.addAssistantMessage(msg.content());
            }
            return firstReply(client.chat().completions().create(builder.build()));
        } finally {
            client.close();
        }
    }

    /**
     * The Gemini SDK has no multi-turn conversation of its own here, so the turns so far are
     * written into one message.
     */
    private String chatGeminiSession(ChatSession session) {
        var fullMessage = new StringBuilder();
        for (var msg : session.messages()) {
            fullMessage
                    .append(msg.role().equals("user") ? "User: " : "Assistant: ")
                    .append(msg.content())
                    .append("\n\n");
        }
        return chatGemini(session.apiKey(), session.model(), session.systemPrompt(), fullMessage.toString());
    }

    private String chatClaudeSession(ChatSession session) {
        AnthropicClient client = clients.anthropic(session.apiKey());
        try {
            var builder = MessageCreateParams.builder()
                    .model(session.model())
                    .maxTokens(2048L)
                    .system(session.systemPrompt());
            for (var msg : session.messages()) {
                if ("user".equals(msg.role())) builder.addUserMessage(msg.content());
                else if ("assistant".equals(msg.role())) builder.addAssistantMessage(msg.content());
            }
            return firstText(client.messages().create(builder.build()).content());
        } finally {
            client.close();
        }
    }

    private static String firstText(List<ContentBlock> content) {
        return content.stream()
                .filter(ContentBlock::isText)
                .map(b -> b.asText().text())
                .findFirst()
                .orElse("");
    }

    private static String firstReply(ChatCompletion completion) {
        return completion.choices().stream()
                .flatMap(List::stream)
                .findFirst()
                .flatMap(ChatCompletion.Choice::message)
                .flatMap(ChatCompletionMessage::content)
                .orElse("");
    }

    /**
     * Reads the model's answer as a JSON array of questions, dropping a surrounding markdown fence
     * first, and keeps the questions whose config maps onto the typed config of the question type.
     */
    private List<GeneratedQuestion> parseAndValidate(String text, QuizQuestionType quizQuestionType) throws Exception {
        text = withoutFence(text);

        var array = Json.MAPPER.readTree(text);
        if (!array.isArray()) throw new RuntimeException("AI did not return a JSON array");

        var results = new ArrayList<GeneratedQuestion>();
        for (var item : array) {
            String title = item.has("title") ? item.get("title").asString() : "";
            if (title.isBlank()) continue;
            if (!item.has("config")) continue;

            var configNode = item.get("config");
            String configJson = Json.MAPPER.writeValueAsString(configNode);

            if (validateConfig(configJson, quizQuestionType)) {
                results.add(new GeneratedQuestion(title, configJson));
            } else {
                log.debug("Skipping invalid question '{}' for type {}", title, quizQuestionType);
            }
        }
        return results;
    }

    private boolean validateConfig(String configJson, QuizQuestionType quizQuestionType) {
        return QuizConfigFit.fits(configJson, quizQuestionType);
    }

    private String chatOpenAi(AiVendor vendor, String apiKey, String model, String systemPrompt, String userMessage) {
        OpenAIClient client = clients.openAi(vendor, apiKey);
        try {
            var params = ChatCompletionCreateParams.builder()
                    .model(model)
                    .addSystemMessage(systemPrompt)
                    .addUserMessage(userMessage)
                    .temperature(0.8)
                    .build();
            return firstReply(client.chat().completions().create(params));
        } finally {
            client.close();
        }
    }

    private List<ModelInfo> fetchOpenAiModels(AiVendor vendor, String apiKey) {
        OpenAIClient client = clients.openAi(vendor, apiKey);
        try {
            return client.models().list().data().orElse(List.of()).stream()
                    .flatMap(model -> model.id().stream())
                    .filter(id -> isChatModel(vendor, id))
                    .map(id -> new ModelInfo(id, id))
                    .sorted(Comparator.comparing(ModelInfo::name))
                    .toList();
        } finally {
            client.close();
        }
    }

    private String chatGemini(String apiKey, String model, String systemPrompt, String userMessage) {
        try (Client client = clients.gemini(apiKey)) {
            var config = GenerateContentConfig.builder()
                    .systemInstruction(Content.fromParts(Part.fromText(systemPrompt)))
                    .build();
            var response = client.models.generateContent(model, userMessage, config);
            return Objects.requireNonNullElse(response.text(), "");
        }
    }

    private List<ModelInfo> fetchGeminiModels(String apiKey) {
        try (Client client = clients.gemini(apiKey)) {
            var response = client.models.list(null);
            var result = new ArrayList<ModelInfo>();
            for (var m : response) {
                String id = m.name().orElse("");
                if (id.startsWith("models/")) id = id.substring(7);
                if (id.isEmpty()) continue;
                String name = m.displayName().orElse(id);
                result.add(new ModelInfo(id, name));
            }
            result.sort(Comparator.comparing(ModelInfo::name));
            return result;
        }
    }

    private String chatClaude(String apiKey, String model, String systemPrompt, String userMessage) {
        AnthropicClient client = clients.anthropic(apiKey);
        try {
            var params = MessageCreateParams.builder()
                    .model(model)
                    .maxTokens(2048L)
                    .system(systemPrompt)
                    .addUserMessage(userMessage)
                    .build();
            return firstText(client.messages().create(params).content());
        } finally {
            client.close();
        }
    }

    private List<ModelInfo> fetchClaudeModels(String apiKey) {
        AnthropicClient client = clients.anthropic(apiKey);
        try {
            var result = new ArrayList<ModelInfo>();
            for (var m : client.models().list().data()) {
                result.add(new ModelInfo(m.id(), m.displayName()));
            }
            result.sort(Comparator.comparing(ModelInfo::name));
            return result;
        } finally {
            client.close();
        }
    }

    public record ChatMessage(String role, String content) {}

    public static class ChatSession {
        private final AiVendor vendor;
        private final String apiKey;
        private final String model;
        private final String systemPrompt;
        private final List<ChatMessage> messages = new ArrayList<>();

        ChatSession(AiVendor vendor, String apiKey, String model, String systemPrompt) {
            this.vendor = vendor;
            this.apiKey = apiKey;
            this.model = model;
            this.systemPrompt = systemPrompt;
        }

        public List<ChatMessage> messages() {
            return messages;
        }

        public AiVendor vendor() {
            return vendor;
        }

        public String apiKey() {
            return apiKey;
        }

        public String model() {
            return model;
        }

        public String systemPrompt() {
            return systemPrompt;
        }

        void addUserMessage(String content) {
            messages.add(new ChatMessage("user", content));
        }

        void addAssistantMessage(String content) {
            messages.add(new ChatMessage("assistant", content));
        }
    }

    public record GeneratedQuestion(String title, String config) {}

    public record ModelInfo(String id, String name) {}
}
