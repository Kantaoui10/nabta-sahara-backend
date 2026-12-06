package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.chat.ChatResponse;
import ma.nabta.sahara.entity.IrrigationRecord;
import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.Recommendation;
import ma.nabta.sahara.entity.User;
import ma.nabta.sahara.repository.IrrigationRecordRepository;
import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.RecommendationRepository;
import ma.nabta.sahara.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class OllamaChatService {

    private final PlotRepository plotRepository;
    private final IrrigationRecordRepository irrigationRecordRepository;
    private final RecommendationRepository recommendationRepository;
    private final UserRepository userRepository;
    private final RestClient restClient;

    @Value("${ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl;

    @Value("${ollama.model:qwen2.5:1.5b}")
    private String ollamaModel;

    public OllamaChatService(
            PlotRepository plotRepository,
            IrrigationRecordRepository irrigationRecordRepository,
            RecommendationRepository recommendationRepository,
            UserRepository userRepository,
            @Value("${ollama.base-url:http://localhost:11434}") String baseUrl) {
        this.plotRepository = plotRepository;
        this.irrigationRecordRepository = irrigationRecordRepository;
        this.recommendationRepository = recommendationRepository;
        this.userRepository = userRepository;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(60000);

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /** Optional "scope" list sent by the UI: when present, only the listed data sources are used. */
    private static boolean scopeAllows(Map<String, Object> context, String source) {
        if (context == null || !(context.get("scope") instanceof java.util.Collection<?> scope)) {
            return true;
        }
        return scope.contains(source);
    }

    public ChatResponse ask(String message, Map<String, Object> context, Long userId) {
        String cleanMessage = (message == null) ? "" : message.trim();
        String lang = resolveLanguage(context, cleanMessage);

        Optional<User> currentUserOpt = (userId != null)
                ? userRepository.findById(userId)
                : Optional.empty();

        List<Plot> userPlots = (userId != null && scopeAllows(context, "plots"))
                ? plotRepository.findByUser_Id(userId)
                : Collections.emptyList();

        List<IrrigationRecord> userRecords = (userId != null && scopeAllows(context, "irrigation"))
                ? irrigationRecordRepository.findByPlot_User_IdOrderByIrrigationDateDesc(userId)
                : Collections.emptyList();

        List<Recommendation> userRecs = (userId != null && scopeAllows(context, "recommendations"))
                ? recommendationRepository.findByPlot_User_IdOrderByCreatedAtDesc(userId)
                : Collections.emptyList();

        if (cleanMessage.isEmpty()) {
            return new ChatResponse(buildWelcomeMessage(lang, currentUserOpt.orElse(null)), "fallback");
        }

        String directAnswer = tryDirectSmartAnswer(
                cleanMessage, lang, currentUserOpt.orElse(null),
                userPlots, userRecords, userRecs, context);

        if (directAnswer != null) {
            return new ChatResponse(directAnswer, ollamaModel + "+verified-agronomy");
        }

        String systemPrompt = buildCompactSystemPrompt(
                currentUserOpt.orElse(null), lang,
                userPlots, userRecords, userRecs, context);

        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", ollamaModel);
            body.put("stream", false);
            body.put("options", Map.of("temperature", 0.15, "top_p", 0.85, "num_predict", 240));
            body.put("messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", cleanMessage)));

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.get("message") instanceof Map<?, ?> msgObj) {
                Object contentObj = msgObj.get("content");
                if (contentObj != null && !contentObj.toString().isBlank()) {
                    String cleaned = sanitizeReply(contentObj.toString().trim(), lang, userPlots);
                    if (!cleaned.isBlank()) {
                        return new ChatResponse(cleaned, ollamaModel);
                    }
                }
            }
        } catch (Exception ex) {
            System.err.println("[OllamaChatService] Ollama unavailable, using smart fallback: " + ex.getMessage());
        }

        return new ChatResponse(
                buildSmartFallback(cleanMessage, lang, currentUserOpt.orElse(null), userPlots, userRecords, userRecs),
                "smart-fallback");
    }

    private String tryDirectSmartAnswer(
            String message, String lang, User user,
            List<Plot> plots, List<IrrigationRecord> records,
            List<Recommendation> recs, Map<String, Object> context) {

        String norm = normalizeArabic(message);

        if (norm.matches(".*(استفيد من التوصيات|الاستفاده من التوصيات|كيف استخدم التوصيات|benefit from recommendations|use recommendations|profiter des recommandations|utiliser les recommandations).*")) {
            if ("fr".equals(lang)) {
                return "Pour tirer pleinement parti des recommandations :\n" +
                        "1. Ouvrez la section Recommandations intelligentes pour consulter les alertes prioritaires.\n" +
                        "2. Appliquez l'action d'irrigation conseillée selon le type de sol et la météo.\n" +
                        "3. Enregistrez l'opération dans Gestion de l'irrigation afin de suivre l'économie d'eau sur le Tableau de bord.";
            }
            if ("en".equals(lang)) {
                return "To get the most out of recommendations:\n" +
                        "1. Open the Smart Recommendations section to review pending alerts by priority.\n" +
                        "2. Apply the suggested irrigation action tailored to your crop and soil.\n" +
                        "3. Log the irrigation in Irrigation Management to track water savings on your Dashboard.";
            }
            return "للاستفادة الكاملة من التوصيات الذكية:\n" +
                    "1. افتح قسم التوصيات الذكية وراجع التنبيهات حسب الأولوية.\n" +
                    "2. طبّق إجراء الري المقترح بما يناسب محصولك ونوع التربة.\n" +
                    "3. سجّل عملية الري في قسم إدارة الري لمتابعة كمية المياه الموفرة في لوحة التحكم.";
        }

        if (norm.matches(".*(افضل وقت للري|متى اسقي|وقت السقي|توقيت الري|best time to irrigate|when to irrigate|meilleur moment pour arroser|quand arroser).*")) {
            if ("fr".equals(lang)) return "Le meilleur moment pour irriguer en climat chaud ou saharien est tôt le matin (avant 08h00) ou en fin d'après-midi (après 17h00) afin de limiter l'évaporation et maximiser l'absorption par les racines.";
            if ("en".equals(lang)) return "The best time to irrigate in hot or desert climates is early in the morning (before 08:00 AM) or late afternoon (after 05:00 PM) to minimize evaporation and improve root water uptake.";
            return "أفضل وقت للري في المناخ الصحراوي والحار هو الصباح الباكر (قبل الساعة 08:00) أو أواخر العصر (بعد الساعة 17:00) لتقليل التبخر وزيادة استفادة الجذور من المياه.";
        }

        if (norm.matches(".*(التربه الرمليه|تربه رمليه|اتعامل مع التربه|sandy soil|sol sableux).*")) {
            if ("fr".equals(lang)) {
                return "Pour gérer efficacement un sol sableux :\n" +
                        "1. Privilégiez le goutte-à-goutte avec des apports fréquents et légers pour éviter le lessivage en profondeur.\n" +
                        "2. Enrichissez le sol avec du compost ou du fumier organique bien décomposé afin d'augmenter la rétention d'eau.\n" +
                        "3. Appliquez un paillage organique (palmes broyées) autour des plants pour réduire l'évaporation.";
            }
            if ("en".equals(lang)) {
                return "To manage sandy soil effectively:\n" +
                        "1. Use drip irrigation with frequent, light watering cycles to prevent deep percolation loss.\n" +
                        "2. Incorporate composted organic matter to improve water-holding capacity.\n" +
                        "3. Apply organic mulching (such as shredded palm fronds) around crops to reduce surface evaporation.";
            }
            return "للتعامل السليم مع التربة الرملية:\n" +
                    "1. اعتمد الري بالتنقيط على دفعات خفيفة ومتقاربة لتقليل تسرب المياه إلى الأعماق.\n" +
                    "2. أضف السماد العضوي المتحلل (الكمبوست) لرفع قدرة التربة على الاحتفاظ بالرطوبة.\n" +
                    "3. غطِّ سطح التربة حول النباتات بسعف النخيل المفروم أو البقايا النباتية لتقليل التبخر.";
        }

        if (norm.matches(".*(الري اليدوي|manual irrigation|irrigation manuelle).*")) {
            BigDecimal manualWater = sumBySource(records, false);
            long manualCount = countBySource(records, false);
            if ("fr".equals(lang)) return String.format("L'irrigation manuelle enregistrée s'élève à %s L (%d opération(s)).", manualWater, manualCount);
            if ("en".equals(lang)) return String.format("Recorded manual irrigation is %s L (%d operation(s)).", manualWater, manualCount);
            return String.format("إجمالي الري اليدوي المسجل حالياً هو %s لتر (عدد العمليات: %d).", manualWater, manualCount);
        }

        if (norm.matches(".*(الري بالتوصيات|ري التوصيات|recommendation irrigation|irrigation recommandee).*")) {
            BigDecimal recWater = sumBySource(records, true);
            long recCount = countBySource(records, true);
            if ("fr".equals(lang)) return String.format("L'irrigation liée aux recommandations s'élève à %s L (%d opération(s)).", recWater, recCount);
            if ("en".equals(lang)) return String.format("Recommendation-linked irrigation is %s L (%d operation(s)).", recWater, recCount);
            return String.format("إجمالي الري المنفذ بناءً على التوصيات هو %s لتر (عدد العمليات: %d).", recWater, recCount);
        }

        if (norm.matches(".*(اجمالي الاستهلاك|كميه المياه|استهلاك المياه|total consumption|total water|consommation totale).*")) {
            BigDecimal totalWater = sumWaterToBigDecimal(records);
            BigDecimal recWater = sumBySource(records, true);
            BigDecimal manualWater = sumBySource(records, false);
            if ("fr".equals(lang)) return String.format("La consommation totale enregistrée est de %s L (%d opérations : %s L via recommandations et %s L en manuel).", totalWater, records.size(), recWater, manualWater);
            if ("en".equals(lang)) return String.format("Total recorded water consumption is %s L (%d operations: %s L recommendation-linked and %s L manual).", totalWater, records.size(), recWater, manualWater);
            return String.format("إجمالي استهلاك المياه المسجل هو %s لتر موزعة على %d عمليات (%s لتر عبر التوصيات و%s لتر ري يدوي).", totalWater, records.size(), recWater, manualWater);
        }

        if (norm.matches(".*(الطقس|درجه الحراره|حاله الجو|weather|temperature|meteo|météo).*")) {
            String weatherCtx = extractWeatherContext(context);
            if (weatherCtx != null) {
                if ("fr".equals(lang)) return "Données météo actuelles : " + weatherCtx + ". Adaptez l'arrosage en conséquence (privilégiez le matin tôt en cas de chaleur).";
                if ("en".equals(lang)) return "Current weather details: " + weatherCtx + ". Adjust irrigation accordingly (prefer early morning during warm weather).";
                return "بيانات الطقس المتوفرة حالياً: " + weatherCtx + ". يُنصح بضبط مواعيد وكميات الري حسب الحرارة والرطوبة لتقليل التبخر.";
            }
            if ("fr".equals(lang)) return "Consultez l'onglet Météo de l'application pour voir la température, l'humidité et le vent en temps réel pour votre région.";
            if ("en".equals(lang)) return "Check the Weather tab in the app for real-time temperature, humidity, and wind speed in your region.";
            return "يمكنك متابعة درجة الحرارة ونسبة الرطوبة وسرعة الرياح لمنطقتك من قسم «الطقس» في القائمة الجانبية.";
        }

        return null;
    }

    /**
     * Language is determined by: (1) explicit "lang" key in context, (2) Arabic script detection,
     * (3) Latin-only text defaults to "en". French is never inferred from individual words to
     * avoid misclassifying English agronomic terms like "irrigation".
     */
    private String resolveLanguage(Map<String, Object> context, String message) {
        // 1. Trust the UI lang signal first.
        if (context != null) {
            Object rawLang = context.get("lang") != null ? context.get("lang") : context.get("language");
            if (rawLang != null) {
                String l = rawLang.toString().toLowerCase(Locale.ROOT).trim();
                if (l.startsWith("fr")) return "fr";
                if (l.startsWith("en")) return "en";
                if (l.startsWith("ar")) return "ar";
            }
        }
        // 2. Arabic script → Arabic.
        if (message != null && message.matches(".*[\\u0600-\\u06FF].*")) {
            return "ar";
        }
        // 3. Any Latin text → English (safe default; actual French messages carry lang=fr).
        if (message != null && message.matches(".*[a-zA-Z]{2,}.*")) {
            return "en";
        }
        return "ar";
    }

    private String buildCompactSystemPrompt(
            User user, String lang,
            List<Plot> plots, List<IrrigationRecord> records,
            List<Recommendation> recs, Map<String, Object> context) {

        String accountName = (user != null && user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName().trim() : "Farmer";

        BigDecimal totalArea = plots.stream()
                .map(Plot::getAreaM2)
                .filter(Objects::nonNull)
                .map(BigDecimal::valueOf)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalWater = sumWaterToBigDecimal(records);
        BigDecimal recWater = sumBySource(records, true);
        BigDecimal manualWater = sumBySource(records, false);

        String plotList = plots.stream()
                .map(p -> p.getName() + " (" + p.getCrop() + ", " + p.getAreaM2() + "m2, " +
                          p.getSoil() + ", " + p.getRegion() + ", stage=" + p.getGrowthStage() + ")")
                .collect(Collectors.joining("; "));

        String langRule = switch (lang) {
            case "fr" -> "Réponds uniquement en français clair et naturel, en 3 phrases maximum, sans t'excuser.";
            case "en" -> "Reply only in clear, natural English, in 3 sentences maximum, without apologizing.";
            default   -> "أجب باللغة العربية الفصحى الواضحة فقط في 3 جمل كحد أقصى، بدون اعتذار أو رموز شرطة سفلية.";
        };

        StringBuilder sb = new StringBuilder();
        sb.append("You are Nabta Sahara's agricultural assistant.\n");
        sb.append(langRule).append("\n");
        sb.append("CRITICAL: Never invent numbers, plot names or water figures. Use only what appears below.\n");
        sb.append("Farmer: ").append(accountName)
          .append(" | Plots (").append(plots.size()).append("): ")
          .append(plotList.isBlank() ? "none" : plotList)
          .append(" | Total area: ").append(totalArea).append(" m2.\n");
        sb.append("Water: total=").append(totalWater)
          .append(" L, recommendation-linked=").append(recWater)
          .append(" L, manual=").append(manualWater)
          .append(" L | Saved recommendations: ").append(recs.size()).append(".\n");

        String weatherCtx = extractWeatherContext(context);
        if (weatherCtx != null) {
            sb.append("Weather: ").append(weatherCtx).append(".\n");
        }

        sb.append("Always give direct, practical farming advice grounded in the data above.");
        return sb.toString();
    }

    /**
     * Sanitises the model reply without deleting technical/crop words.
     * Only removes obvious junk: Chinese/Korean/Japanese characters,
     * excessive whitespace, and markdown bold markers.
     */
    private String sanitizeReply(String reply, String lang, List<Plot> plots) {
        String clean = reply
                .replaceAll("\\*\\*", "")
                .replaceAll("[\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\ud7af]+", "")
                .replaceAll("_+", " ")
                .replaceAll("\\s{2,}", " ")
                .trim();

        return clean;
    }

    private String extractWeatherContext(Map<String, Object> context) {
        if (context == null || context.isEmpty()) return null;

        // Check for the structured weather object the frontend now sends.
        Object w = context.get("weather");
        if (w instanceof Map<?, ?> wMap && !wMap.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            if (wMap.get("temperatureC") != null) sb.append("temp=").append(wMap.get("temperatureC")).append("°C");
            if (wMap.get("humidityPercent") != null) sb.append(", humidity=").append(wMap.get("humidityPercent")).append("%");
            if (wMap.get("windSpeedKmh") != null) sb.append(", wind=").append(wMap.get("windSpeedKmh")).append("km/h");
            if (wMap.get("rainProbability") != null) sb.append(", rain=").append(wMap.get("rainProbability")).append("%");
            if (wMap.get("alertType") != null && !"NORMAL".equals(wMap.get("alertType"))) sb.append(", alert=").append(wMap.get("alertType"));
            if (wMap.get("cityId") != null) sb.append(", city=").append(wMap.get("cityId"));
            return sb.length() > 0 ? sb.toString() : null;
        }

        return null;
    }

    private String buildSmartFallback(
            String message, String lang, User user,
            List<Plot> plots, List<IrrigationRecord> records,
            List<Recommendation> recs) {

        String norm = normalizeArabic(message);
        BigDecimal totalWater = sumWaterToBigDecimal(records);

        // Match on plot-related questions.
        if (norm.matches(".*(عدد|كم|اراض|مسجل|plots|parcelles).*")) {
            String names = plots.stream().map(Plot::getName).filter(Objects::nonNull).collect(Collectors.joining("، "));
            if ("fr".equals(lang)) return "Vous avez " + plots.size() + " parcelle(s) : " + names + ".";
            if ("en".equals(lang)) return "You have " + plots.size() + " registered plot(s): " + names + ".";
            return "لديك " + plots.size() + " أراضٍ مسجلة: " + names + ".";
        }

        if (norm.matches(".*(ملخص|احصائيات|استهلاك|مياه|summary|stats|water|consommation).*")) {
            if ("fr".equals(lang)) return String.format("Résumé : %d parcelle(s), %d irrigation(s) (%s L total), %d recommandation(s).", plots.size(), records.size(), totalWater, recs.size());
            if ("en".equals(lang)) return String.format("Summary: %d plot(s), %d irrigation(s) (%s L total), %d recommendation(s).", plots.size(), records.size(), totalWater, recs.size());
            return String.format("ملخص بياناتك: %d أراضٍ مسجلة، و%d سجلات ري بإجمالي %s لتر، و%d توصيات.", plots.size(), records.size(), totalWater, recs.size());
        }

        return buildWelcomeMessage(lang, user);
    }

    private BigDecimal sumBySource(List<IrrigationRecord> items, boolean recommendationLinked) {
        if (items == null || items.isEmpty()) return BigDecimal.ZERO;
        BigDecimal sum = BigDecimal.ZERO;
        for (IrrigationRecord ir : items) {
            if (ir == null) continue;
            String src = Objects.toString(ir.getSource(), "").toUpperCase(Locale.ROOT);
            boolean isRec = src.contains("REC") || src.contains("AI") || src.contains("AUTO");
            if (isRec == recommendationLinked) {
                sum = sum.add(toBigDecimal(ir.getWaterAmountLiters()));
            }
        }
        return sum;
    }

    private long countBySource(List<IrrigationRecord> items, boolean recommendationLinked) {
        if (items == null || items.isEmpty()) return 0;
        long count = 0;
        for (IrrigationRecord ir : items) {
            if (ir == null) continue;
            String src = Objects.toString(ir.getSource(), "").toUpperCase(Locale.ROOT);
            boolean isRec = src.contains("REC") || src.contains("AI") || src.contains("AUTO");
            if (isRec == recommendationLinked) count++;
        }
        return count;
    }

    private String buildWelcomeMessage(String lang, User user) {
        String nameSuffix = (user != null && user.getFullName() != null && !user.getFullName().isBlank())
                ? " (" + user.getFullName().trim() + ")" : "";
        if ("fr".equals(lang)) return "Je suis l'assistant agricole de Nabta Sahara" + nameSuffix + ". Posez-moi vos questions sur vos parcelles, l'irrigation, la météo ou les recommandations.";
        if ("en".equals(lang)) return "I am the Nabta Sahara agricultural assistant" + nameSuffix + ". Ask me about your plots, irrigation, weather, or recommendations.";
        return "أنا مساعد نبتة الصحراء" + nameSuffix + "؛ يمكنك سؤالي عن أراضيك أو الري أو الطقس أو التوصيات.";
    }

    private String normalizeArabic(String input) {
        if (input == null) return "";
        String s = Normalizer.normalize(input, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replace('ة', 'ه').replace('ى', 'ي');
        return s.replaceAll("[\\p{Mn}]", "").trim();
    }

    private BigDecimal sumWaterToBigDecimal(List<IrrigationRecord> items) {
        if (items == null || items.isEmpty()) return BigDecimal.ZERO;
        BigDecimal sum = BigDecimal.ZERO;
        for (IrrigationRecord item : items) {
            if (item == null) continue;
            sum = sum.add(toBigDecimal(item.getWaterAmountLiters()));
        }
        return sum;
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null) return BigDecimal.ZERO;
        if (val instanceof BigDecimal bd) return bd;
        if (val instanceof Integer i) return BigDecimal.valueOf(i.longValue());
        if (val instanceof Long l) return BigDecimal.valueOf(l);
        if (val instanceof Double d) return Double.isFinite(d) ? BigDecimal.valueOf(d) : BigDecimal.ZERO;
        if (val instanceof Float f) return Float.isFinite(f) ? BigDecimal.valueOf(f.doubleValue()) : BigDecimal.ZERO;
        if (val instanceof Number n) return new BigDecimal(n.toString());
        try {
            String s = val.toString().trim();
            return s.isEmpty() ? BigDecimal.ZERO : new BigDecimal(s);
        } catch (Exception ignored) {
            return BigDecimal.ZERO;
        }
    }
}