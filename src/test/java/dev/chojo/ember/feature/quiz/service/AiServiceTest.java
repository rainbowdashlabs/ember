/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.openai.client.OpenAIClient;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionMessage;
import com.openai.models.models.Model;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.StationAiProvider;
import dev.chojo.ember.feature.quiz.repository.AiProviderRepository;
import dev.chojo.ember.feature.quiz.service.AiService.ModelInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Every vendor client is built for one call and closed when that call ends, whether it answered
 * or failed, and the provider picks the vendor client.
 */
class AiServiceTest {

    private AiClientFactory clients;
    private AiService service;
    private AiProviderRepository stations;
    private AiCredentialService credentials;

    @BeforeEach
    void setUp() {
        clients = mock(AiClientFactory.class);
        stations = mock(AiProviderRepository.class);
        credentials = mock(AiCredentialService.class);
        service = new AiService(stations, clients, credentials);
    }

    @Test
    void theKeyComesFromThePersonThenTheStation() {
        when(credentials.stationKey(1, AiVendor.CLAUDE)).thenReturn(Optional.of("station"));
        when(credentials.keyFor(7, AiVendor.CLAUDE)).thenReturn(Optional.of("personal"));
        when(clients.anthropic(anyString())).thenThrow(new IllegalStateException("offline"));

        assertThrows(RuntimeException.class, () -> service.generate(1, 7, AiVendor.CLAUDE, null, "Q", "A", 1, null));
        assertThrows(RuntimeException.class, () -> service.generate(1, 8, AiVendor.CLAUDE, null, "Q", "A", 1, null));

        verify(clients).anthropic("personal");
        verify(clients).anthropic("station");
    }

    @Test
    void aTypedKeyIsTriedForTheModelListBeforeTheStoredOne() {
        when(credentials.keyFor(7, AiVendor.CLAUDE)).thenReturn(Optional.of("personal"));
        when(clients.anthropic(anyString())).thenThrow(new IllegalStateException("offline"));

        assertThrows(RuntimeException.class, () -> service.fetchModels(1, 7, AiVendor.CLAUDE, "typed"));
        assertThrows(RuntimeException.class, () -> service.fetchModels(1, 7, AiVendor.CLAUDE, " "));

        verify(clients).anthropic("typed");
        verify(clients).anthropic("personal");
    }

    @Test
    void withoutAnyKeyNothingIsCalled() {
        assertThrows(
                IllegalArgumentException.class, () -> service.generate(1, 7, AiVendor.CLAUDE, null, "Q", "A", 1, null));
        assertThrows(IllegalArgumentException.class, () -> service.fetchModels(1, 7, AiVendor.CLAUDE, null));

        verifyNoInteractions(clients);
    }

    @Test
    void aConnectionNeedsAKey() {
        when(credentials.keyFor(7, AiVendor.CLAUDE)).thenReturn(Optional.of(" "));

        assertTrue(service.connection(1, 7, AiVendor.CLAUDE, null).isEmpty());
    }

    @Test
    void aConnectionTakesTheModelAskedForThenTheStationsThenTheVendors() {
        when(credentials.stationKey(1, AiVendor.CLAUDE)).thenReturn(Optional.of("station"));
        when(stations.findByProvider(1, AiVendor.CLAUDE))
                .thenReturn(Optional.of(new StationAiProvider(1, 1, AiVendor.CLAUDE, "sealed", "station-model")));

        var asked = service.connection(1, 7, AiVendor.CLAUDE, "asked-model").orElseThrow();
        var stationModel = service.connection(1, 7, AiVendor.CLAUDE, " ").orElseThrow();
        when(stations.findByProvider(1, AiVendor.CLAUDE)).thenReturn(Optional.empty());
        var vendorModel = service.connection(1, 7, AiVendor.CLAUDE, null).orElseThrow();

        assertEquals("asked-model", asked.model());
        assertEquals("station-model", stationModel.model());
        assertEquals(AiVendor.CLAUDE.defaultModel(), vendorModel.model());
        assertEquals("station", vendorModel.apiKey());
        assertFalse(vendorModel.toString().contains("station"));
    }

    @Test
    void aStationKeyIsSavedThroughTheCredentialsSoItIsEncrypted() {
        service.saveProvider(1, AiVendor.OPENAI, "sk-station", "gpt-4o");

        verify(credentials).saveStationKey(1, AiVendor.OPENAI, "sk-station", "gpt-4o");
        verifyNoInteractions(stations);
    }

    @Test
    void anOpenAiClientIsClosedWhenTheCallFails() {
        OpenAIClient client = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        when(credentials.keyFor(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);
        when(client.chat().completions().create(any(ChatCompletionCreateParams.class)))
                .thenThrow(new IllegalStateException("offline"));

        assertThrows(RuntimeException.class, () -> service.generate(1, 1, AiVendor.OPENAI, null, "Q", "A", 3, null));

        verify(client).close();
    }

    @Test
    void anAnthropicClientIsClosedAfterAnAnswer() {
        AnthropicClient client = mock(AnthropicClient.class, RETURNS_DEEP_STUBS);
        Message message = mock(Message.class);
        ContentBlock block = mock(ContentBlock.class, RETURNS_DEEP_STUBS);
        when(block.isText()).thenReturn(true);
        when(block.asText().text()).thenReturn("first\nsecond\n\nthird");
        when(message.content()).thenReturn(List.of(block));
        when(client.messages().create(any(MessageCreateParams.class))).thenReturn(message);
        when(credentials.keyFor(1, AiVendor.CLAUDE)).thenReturn(Optional.of("key"));
        when(clients.anthropic("key")).thenReturn(client);

        assertEquals(List.of("first", "second"), service.generate(1, 1, AiVendor.CLAUDE, null, "Q", "A", 2, null));

        verify(client).close();
    }

    @Test
    void anAnthropicClientIsClosedWhenListingModelsFails() {
        AnthropicClient client = mock(AnthropicClient.class, RETURNS_DEEP_STUBS);
        when(clients.anthropic("key")).thenReturn(client);
        when(client.models().list()).thenThrow(new IllegalStateException("offline"));

        assertThrows(RuntimeException.class, () -> service.fetchModels(1, 1, AiVendor.CLAUDE, "key"));

        verify(client).close();
    }

    @Test
    void aSessionTurnClosesItsClient() {
        OpenAIClient client = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        when(credentials.stationKey(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);
        when(client.chat().completions().create(any(ChatCompletionCreateParams.class)))
                .thenThrow(new IllegalStateException("offline"));
        var session = service.createQuestionSession(
                1,
                1,
                AiVendor.OPENAI,
                null,
                QuizQuestionType.TRUE_FALSE,
                GenerationShape.none(),
                "prompt",
                "de",
                null,
                null,
                null,
                List.of(),
                null);

        assertTrue(service.generateNextQuestion(session, QuizQuestionType.TRUE_FALSE, null)
                .isEmpty());

        verify(client).close();
    }

    @ParameterizedTest
    @EnumSource(
            value = AiVendor.class,
            names = {"DEEPSEEK", "MISTRAL"})
    void anOpenAiCompatibleVendorAnswersThroughTheOpenAiPathWithItsDefaultModel(AiVendor vendor) {
        OpenAIClient client = answering("first\nsecond\nthird");
        when(credentials.keyFor(1, vendor)).thenReturn(Optional.of("v-key"));
        when(clients.openAi(vendor, "v-key")).thenReturn(client);

        assertEquals(List.of("first", "second"), service.generate(1, 1, vendor, null, "Q", "A", 2, null));

        var sent = ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(client.chat().completions()).create(sent.capture());
        assertEquals(
                vendor.defaultModel(), sent.getValue().model().orElseThrow().asString());
        assertOnlyWhatEveryOpenAiCompatibleVendorTakes(sent.getValue());
        verify(client).close();
    }

    /** Suggested distractors leave out entries the side already has and stop at the number asked for. */
    @Test
    void connectDistractorsSkipWhatTheSideAlreadyHas() {
        OpenAIClient client = answering("Drehleiter\nRüstwagen\n\nELW\nMTW");
        when(credentials.keyFor(1, AiVendor.DEEPSEEK)).thenReturn(Optional.of("v-key"));
        when(clients.openAi(AiVendor.DEEPSEEK, "v-key")).thenReturn(client);
        var connect = new QuestionConfig.Connect(
                List.of(
                        new QuestionConfig.Connect.Pair("LF", "Löschfahrzeug"),
                        new QuestionConfig.Connect.Pair("DLK", "Drehleiter")),
                List.of("Rüstwagen"),
                QuestionConfig.Connect.Side.RIGHT,
                1);

        var suggested = service.connectDistractors(1, 1, AiVendor.DEEPSEEK, null, "Ordne zu", connect, 2, null);

        assertEquals(List.of("ELW", "MTW"), suggested);
        verify(client).close();
    }

    @ParameterizedTest
    @EnumSource(
            value = AiVendor.class,
            names = {"DEEPSEEK", "MISTRAL"})
    void anOpenAiCompatibleSessionWritesQuestionsTurnByTurn(AiVendor vendor) {
        OpenAIClient client = answering("""
                ```json
                [{"title":"Wasser löscht Fettbrände","config":{"correctAnswer":false}}]
                ```""");
        when(credentials.stationKey(1, vendor)).thenReturn(Optional.of("v-key"));
        when(clients.openAi(vendor, "v-key")).thenReturn(client);
        var session = service.createQuestionSession(
                1,
                1,
                vendor,
                "chosen-model",
                QuizQuestionType.TRUE_FALSE,
                GenerationShape.none(),
                "Brandschutz",
                "de",
                null,
                null,
                null,
                List.of(),
                "Erste Stufe");

        var first = service.generateNextQuestion(session, QuizQuestionType.TRUE_FALSE, "Zweite Stufe");
        service.generateNextQuestion(session, QuizQuestionType.TRUE_FALSE, null);

        assertEquals("Wasser löscht Fettbrände", first.getFirst().title());
        var sent = ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(client.chat().completions(), times(2)).create(sent.capture());
        assertEquals("chosen-model", sent.getValue().model().orElseThrow().asString());
        assertEquals(4, sent.getValue().messages().orElseThrow().size(), "system, first ask, the answer, the next ask");
        assertTrue(session.messages().getFirst().content().endsWith("Erste Stufe"));
        assertTrue(session.messages().get(2).content().endsWith("Zweite Stufe"));
        assertOnlyWhatEveryOpenAiCompatibleVendorTakes(sent.getValue());
        verify(client, times(2)).close();
    }

    @Test
    void deepSeekListsItsOwnChatModels() {
        OpenAIClient client = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        when(clients.openAi(AiVendor.DEEPSEEK, "ds-key")).thenReturn(client);
        var listed = List.of(model("deepseek-reasoner"), model("deepseek-chat"), model("text-embedding-x"));
        when(client.models().list().data()).thenReturn(Optional.of(listed));

        assertEquals(
                List.of(
                        new ModelInfo("deepseek-chat", "deepseek-chat"),
                        new ModelInfo("deepseek-reasoner", "deepseek-reasoner")),
                service.fetchModels(1, 1, AiVendor.DEEPSEEK, "ds-key"));
        verify(client).close();
    }

    @Test
    void mistralListsItsChatModelsWithoutEmbeddingsModerationOrOcr() {
        OpenAIClient client = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        when(clients.openAi(AiVendor.MISTRAL, "m-key")).thenReturn(client);
        var listed = List.of(
                model("mistral-small-latest"),
                model("mistral-embed"),
                model("mistral-moderation-latest"),
                model("mistral-ocr-latest"),
                model("pixtral-large-latest"));
        when(client.models().list().data()).thenReturn(Optional.of(listed));

        assertEquals(
                List.of(
                        new ModelInfo("mistral-small-latest", "mistral-small-latest"),
                        new ModelInfo("pixtral-large-latest", "pixtral-large-latest")),
                service.fetchModels(1, 1, AiVendor.MISTRAL, "m-key"));
        verify(client).close();
    }

    @Test
    void openAiStillOffersOnlyItsChatFamilies() {
        OpenAIClient client = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);
        var listed = List.of(model("gpt-4o-mini"), model("deepseek-chat"));
        when(client.models().list().data()).thenReturn(Optional.of(listed));

        assertEquals(
                List.of(new ModelInfo("gpt-4o-mini", "gpt-4o-mini")),
                service.fetchModels(1, 1, AiVendor.OPENAI, "key"));
    }

    /**
     * Structured output, tool use and a token limit are what OpenAI-compatible vendors disagree on,
     * so the OpenAI path sends none of them and asks for the JSON in the prompt instead.
     */
    private static void assertOnlyWhatEveryOpenAiCompatibleVendorTakes(ChatCompletionCreateParams params) {
        assertTrue(params.responseFormat().isEmpty());
        assertTrue(params.tools().isEmpty());
        assertTrue(params.maxTokens().isEmpty());
        assertTrue(params.maxCompletionTokens().isEmpty());
    }

    @Test
    void aConversionAnswersTheRewrittenQuestionOfTheTargetType() {
        OpenAIClient client = answering("""
                [{"title":"Wofür steht PSA?","config":{"options":[{"text":"Persönliche Schutzausrüstung","correct":true},\
                {"text":"Pflicht-Schutzanzug","correct":false}],"pointsPerCorrect":1}}]""");
        when(credentials.stationKey(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);

        var converted = service.convertQuestion(
                1, 1, AiVendor.OPENAI, null, "Frage: Wofür steht PSA?", QuizQuestionType.MULTIPLE_CHOICE, null);

        assertEquals("Wofür steht PSA?", converted.title());
        assertTrue(converted.config().contains("Pflicht-Schutzanzug"));
        verify(client).close();
    }

    @Test
    void aConversionWithoutAFittingAnswerIsRefusedByItsCause() {
        OpenAIClient client = answering("[{\"title\":\"Nur Text\",\"config\":{}}]");
        when(credentials.stationKey(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);

        assertThrows(
                IllegalStateException.class,
                () -> service.convertQuestion(
                        1, 1, AiVendor.OPENAI, null, "Frage", QuizQuestionType.MULTIPLE_CHOICE, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.convertQuestion(
                        2, 2, AiVendor.CLAUDE, null, "Frage", QuizQuestionType.MULTIPLE_CHOICE, null));
    }

    private static OpenAIClient answering(String text) {
        OpenAIClient client = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        ChatCompletion completion = mock(ChatCompletion.class);
        ChatCompletion.Choice choice = mock(ChatCompletion.Choice.class);
        ChatCompletionMessage message = mock(ChatCompletionMessage.class);
        when(message.content()).thenReturn(Optional.of(text));
        when(choice.message()).thenReturn(Optional.of(message));
        when(completion.choices()).thenReturn(Optional.of(List.of(choice)));
        when(client.chat().completions().create(any(ChatCompletionCreateParams.class)))
                .thenReturn(completion);
        return client;
    }

    private static Model model(String id) {
        Model model = mock(Model.class);
        when(model.id()).thenReturn(Optional.of(id));
        return model;
    }

    @Test
    void thePromptNamesOnlyTheCatalogsOwnLevel() {
        var catalog = new AiCatalogContext("Brandlehre", "", DifficultyRange.level(3), "de");

        String difficulty = service.difficultyOf(catalog, "de");

        assertTrue(difficulty.contains("Jugendfeuerwehr, erstes Jahr"));
        assertFalse(difficulty.contains("Allgemeinwissen"));
        assertFalse(difficulty.contains("Experte"));
        assertEquals("", service.difficultyOf(new AiCatalogContext("Brandlehre", "", DifficultyRange.ANY, "de"), "de"));
        assertEquals("", service.difficultyOf(null, "de"));
    }

    /** One question is asked for at one level, named in the catalog's language without the scale's label. */
    @Test
    void aQuestionIsAskedForAtOneLevel() {
        String request =
                service.levelRequest(5, new AiCatalogContext("Brandlehre", "", DifficultyRange.ANY, "de"), "en");

        assertTrue(request.startsWith("Schreibe genau diese Frage auf dieser Schwierigkeit: Truppmann Teil 1"));
        assertEquals("", service.levelRequest(11, null, null));
        assertTrue(service.levelRequest(5, null, "en").startsWith("Write exactly this question"));
    }

    /** A range gives the AI its easiest and its hardest level, and nothing of the scale beyond them. */
    @Test
    void thePromptNamesBothBoundsOfTheCatalogsRange() {
        var catalog = new AiCatalogContext("Brandlehre", "", new DifficultyRange(3, 5), "de");

        String difficulty = service.difficultyOf(catalog, "de");

        assertTrue(difficulty.contains("zwischen diesen beiden Stufen"));
        assertFalse(difficulty.contains("Stufe: Schwierigkeit:"));
        assertTrue(difficulty.contains("Jugendfeuerwehr, erstes Jahr"));
        assertTrue(difficulty.contains("Truppmann Teil 1"));
        assertFalse(difficulty.contains("Jugendflamme Stufe 3"));
        assertFalse(difficulty.contains("Experte"));
    }

    @Test
    void typesWithWrongAnswersCarryTheRulesForThem() {
        assertTrue(service.typePrompt(QuizQuestionType.MULTIPLE_CHOICE, "de").contains("typische Verwechslungen"));
        assertTrue(service.typePrompt(QuizQuestionType.CONNECT, "en").contains("typical mix-ups"));
        assertFalse(service.typePrompt(QuizQuestionType.TRUE_FALSE, "de").contains("typische Verwechslungen"));
    }

    @Test
    void theChosenPartsReplaceTheFixedNumbersOfEveryTypePrompt() {
        var choice = new GenerationShape(
                        new GenerationShape.ShapeRange(2, 3),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)
                .completedFor(QuizQuestionType.MULTIPLE_CHOICE);
        String prompt = service.typePrompt(QuizQuestionType.MULTIPLE_CHOICE, choice, "de");

        assertTrue(prompt.contains("- Jede Frage hat 2 bis 3 richtige Antworten."));
        assertTrue(prompt.contains("- Jede Frage hat 2 bis 3 falsche Antworten."));
        for (var type : QuizQuestionType.values()) {
            if (!type.writtenByAi()) continue;
            for (var locale : List.of("de", "en")) {
                assertFalse(service.typePrompt(type, locale).contains("{shape}"), type + " " + locale);
            }
        }
        assertTrue(service.typePrompt(QuizQuestionType.ENUMERATION, "en").contains("- requiredCount is 3:"));
    }

    @Test
    void aGapTextWithoutWrongWordsLeavesThemOutInBothLanguages() {
        var typedGaps = new GenerationShape(null, null, null, null, null, null, null, null, false, null, null, null)
                .completedFor(QuizQuestionType.FILL_IN_THE_BLANK);

        assertTrue(service.typePrompt(QuizQuestionType.FILL_IN_THE_BLANK, typedGaps, "de")
                .contains("- Es gibt keine falschen Wörter: \"distractors\" weglassen."));
        assertTrue(service.typePrompt(QuizQuestionType.FILL_IN_THE_BLANK, typedGaps, "en")
                .contains("- There are no wrong words: leave out \"distractors\"."));
        assertTrue(service.typePrompt(QuizQuestionType.FILL_IN_THE_BLANK, typedGaps, "en")
                .contains("- config.text consists of 1 to 5 sentences."));
    }

    @Test
    void theCatalogIsNamedInTheMessage() {
        assertEquals(
                "\n\nKatalog: Brandlehre\nBeschreibung: Für die Jugendflamme",
                AiService.catalogLines(
                        new AiCatalogContext("Brandlehre", "Für die Jugendflamme", DifficultyRange.ANY, "de")));
        assertEquals(
                "\n\nKatalog: Brandlehre",
                AiService.catalogLines(new AiCatalogContext("Brandlehre", "", DifficultyRange.level(5), "de")));
        assertEquals("", AiService.catalogLines(null));
    }

    @Test
    void wrongAnswersAreAskedForWithTheCatalogItsLevelAndTheRules() {
        OpenAIClient client = answering("Grün");
        when(credentials.stationKey(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);

        service.generate(
                1,
                1,
                AiVendor.OPENAI,
                null,
                "Farbe?",
                "Rot",
                1,
                new AiCatalogContext("Farbenlehre", "", DifficultyRange.level(9), "de"));

        var sent = ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(client.chat().completions()).create(sent.capture());
        String messages = sent.getValue().messages().toString();
        assertTrue(messages.contains("typische Verwechslungen"));
        assertTrue(messages.contains("Gruppenführer"));
        assertFalse(messages.contains("Truppführer"));
        assertTrue(messages.contains("Katalog: Farbenlehre"));
    }

    @Test
    void aConversionKeepsTheQuestionsOwnLevel() {
        OpenAIClient client = answering("[]");
        when(credentials.stationKey(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);

        assertThrows(
                IllegalStateException.class,
                () -> service.convertQuestion(
                        1,
                        1,
                        AiVendor.OPENAI,
                        null,
                        "Frage",
                        QuizQuestionType.MULTIPLE_CHOICE,
                        new AiCatalogContext("Farbenlehre", "", DifficultyRange.level(9), "de")));

        var sent = ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(client.chat().completions()).create(sent.capture());
        String messages = sent.getValue().messages().toString();
        assertFalse(messages.contains("Gruppenführer"));
        assertTrue(messages.contains("Katalog: Farbenlehre"));
    }

    @Test
    void aRegenerationKeepsTheTypeAndHandsOnTheCorrection() {
        OpenAIClient client = answering("[]");
        when(credentials.stationKey(1, AiVendor.OPENAI)).thenReturn(Optional.of("key"));
        when(clients.openAi(AiVendor.OPENAI, "key")).thenReturn(client);

        assertThrows(
                IllegalStateException.class,
                () -> service.regenerateQuestion(
                        1,
                        1,
                        AiVendor.OPENAI,
                        null,
                        "Frage: Wofür steht PSA?",
                        QuizQuestionType.MULTIPLE_CHOICE,
                        GenerationShape.defaultsFor(QuizQuestionType.MULTIPLE_CHOICE),
                        "Die richtige Antwort ist Schutzausrüstung",
                        new AiCatalogContext("Grundwissen", "", DifficultyRange.level(2), "de"),
                        "Stufe zwei"));

        var sent = ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(client.chat().completions()).create(sent.capture());
        String messages = sent.getValue().messages().toString();
        assertTrue(messages.contains("Der Fragetyp bleibt gleich"));
        assertTrue(messages.contains("Stufe zwei"));
        assertTrue(messages.contains("typische Verwechslungen"));
        assertTrue(messages.contains("Einstieg"));
        assertTrue(messages.contains("Korrektur: Die richtige Antwort ist Schutzausrüstung"));
        assertTrue(messages.contains("Katalog: Grundwissen"));
    }

    @Test
    void findingsAreReadWithUnknownKindsAsOtherAndEmptyOnesDropped() {
        var findings = AiService.parseFindings("""
                ```json
                [{"kind":"guessable","text":"Die Antwort steht in der Frage."},
                 {"kind":"WHATEVER","text":"Seltsam."},
                 {"kind":"UNCLEAR","text":"  "}]
                ```""");

        assertEquals(
                List.of(
                        new QuizFinding(QuizFinding.Kind.GUESSABLE, "Die Antwort steht in der Frage."),
                        new QuizFinding(QuizFinding.Kind.OTHER, "Seltsam.")),
                findings);
        assertEquals(List.of(), AiService.parseFindings("[]"));
    }

    @Test
    void aRatingIsTheFirstNumberOnTheScale() {
        assertEquals(6, AiService.parseLevel("Stufe 6"));
        assertEquals(10, AiService.parseLevel("10"));
        assertThrows(IllegalStateException.class, () -> AiService.parseLevel("keine Ahnung"));
        assertThrows(IllegalStateException.class, () -> AiService.parseLevel("11"));
        assertThrows(IllegalStateException.class, () -> AiService.parseLevel("0"));
    }

    @Test
    void theRatingScaleHoldsEveryLevelOfTheOneDescription() {
        String scale = service.scale("de");

        assertTrue(scale.startsWith("1: Allgemeinwissen."));
        assertTrue(scale.contains("\n10: Experte mit fünf Jahren Erfahrung."));
        assertEquals(10, scale.lines().count());
        assertFalse(scale.contains("Schwierigkeit:"));
        assertThrows(IllegalStateException.class, () -> AiService.parseLevel("12345678901"));
    }

    @Test
    void aGradeIsPutOnTheStepAndInsideTheQuestionsPoints() {
        var grade = AiService.parseGrade(
                "```json\n{\"points\": 1.4, \"reason\": \"Fast richtig.\", \"beyondSamples\": true}\n```", 2, 0.5);
        assertEquals(1.5, grade.points());
        assertEquals("Fast richtig.", grade.reason());
        assertTrue(grade.beyondSamples());

        assertEquals(
                2,
                AiService.parseGrade("{\"points\": 9, \"reason\": \"\"}", 2, 1).points());
        assertEquals(0, AiService.parseGrade("{\"points\": -3}", 2, 1).points());
        assertThrows(IllegalStateException.class, () -> AiService.parseGrade("{\"reason\": \"x\"}", 2, 1));
    }

    @Test
    void aVerdictPerPartIsReadAndMissingPartsCountAsWrong() {
        var grade = AiService.parseParts("```json\n{\"parts\": [true], \"reason\": \"Eins passt.\"}\n```", 3);

        assertEquals(List.of(true, false, false), grade.parts());
        assertEquals("Eins passt.", grade.reason());
        assertThrows(IllegalStateException.class, () -> AiService.parseParts("{\"reason\": \"x\"}", 1));
    }
}
