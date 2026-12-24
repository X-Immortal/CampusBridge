package com.campusbridge.common.contentcheck;

import com.github.houbb.sensitive.word.bs.SensitiveWordBs;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public final class ContentChecker {
    public enum Mode { IMMEDIATE, MODERATED, MODERATED_ALLOW_CONTACT }
    public enum Verdict { PASS, REVIEW, REJECT }
    public enum HitType { NONE, RED_LINE, CONTACT, SUSPICIOUS }
    public record Result(Verdict verdict, HitType hitType, String hit) {}

    private static final Result PASS = new Result(Verdict.PASS, HitType.NONE, null);
    private static final Pattern SEPARATORS = Pattern.compile("[\\p{P}\\p{Z}\\p{S}\\p{Cf}\\s]+");
    private static final Pattern MOBILE = Pattern.compile("(?<![0-9])1[3-9][0-9]{9}(?![0-9])");
    private static final Pattern EMAIL = Pattern.compile("[a-z0-9._%+-]+@[a-z0-9-]+(?:\\.[a-z0-9-]+)+");
    private final SensitiveWordBs redLines = dictionary("red-lines");
    private final SensitiveWordBs contacts = dictionary("contact");
    private final SensitiveWordBs review = dictionary("review");

    public Result check(Mode mode, String... fields) {
        Result result = PASS;
        for (String field : fields) {
            if (field == null) {
                continue;
            }
            String normalized = Normalizer.normalize(field, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
            String text = SEPARATORS.matcher(normalized).replaceAll("");
            String hit = redLines.findFirst(text);
            if (hit != null && !hit.isEmpty()) {
                return new Result(Verdict.REJECT, HitType.RED_LINE, hit);
            }
            if (mode != Mode.MODERATED_ALLOW_CONTACT) {
                hit = findContact(text, normalized);
                if (hit != null) {
                    return new Result(Verdict.REJECT, HitType.CONTACT, hit);
                }
            }
            if (mode != Mode.IMMEDIATE && result.verdict() == Verdict.PASS) {
                hit = review.findFirst(text);
                if (hit != null && !hit.isEmpty()) {
                    result = new Result(Verdict.REVIEW, HitType.SUSPICIOUS, hit);
                }
            }
        }
        return result;
    }

    private String findContact(String text, String normalized) {
        String word = contacts.findFirst(text);
        if (word != null && !word.isEmpty()) {
            return word;
        }
        var mobile = MOBILE.matcher(text);
        if (mobile.find()) {
            return mobile.group();
        }
        var email = EMAIL.matcher(normalized);
        return email.find() ? email.group() : null;
    }

    private static SensitiveWordBs dictionary(String name) {
        return SensitiveWordBs.newInstance().wordDeny(() -> words(name)).wordAllow(() -> words("allow"))
                .wordTag(word -> Set.of()).init();
    }

    private static List<String> words(String name) {
        try {
            String data = new ClassPathResource("contentcheck/" + name + ".txt")
                    .getContentAsString(StandardCharsets.UTF_8);
            return Arrays.stream(data.split("\\R")).map(String::strip).filter(word -> !word.isEmpty()).toList();
        } catch (IOException ex) {
            throw new IllegalStateException("无法读取文本检查词表 " + name, ex);
        }
    }
}
