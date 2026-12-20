package com.campusbridge.common.contentcheck;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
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
    public enum Mode { MODERATED, IMMEDIATE }
    public enum Verdict { PASS, REVIEW, REJECT }
    public record Result(Verdict verdict, String reason) {
        public void requireAllowed() {
            if (verdict == Verdict.REJECT) {
                throw new BusinessException(ErrorCode.CONTENT_BLOCKED, CONTACT_REASON.equals(reason)
                        ? "公开内容里不能留联系方式，请删除后再提交" : ErrorCode.CONTENT_BLOCKED.getDefaultMessage());
            }
        }
    }

    private static final String CONTACT_REASON = "联系方式";
    private static final Pattern SEPARATORS = Pattern.compile("[\\p{P}\\p{Z}\\p{S}\\p{Cf}\\s]+");
    private static final Pattern MOBILE = Pattern.compile("(?<![0-9])1[3-9][0-9]{9}(?![0-9])");
    private static final Pattern EMAIL = Pattern.compile("[a-z0-9._%+-]+@[a-z0-9-]+(?:\\.[a-z0-9-]+)+");
    private final SensitiveWordBs redLines = dictionary("red-lines");
    private final SensitiveWordBs contacts = dictionary("contact");
    private final SensitiveWordBs review = dictionary("review");

    public Result check(Mode mode, String... fields) {
        Result result = new Result(Verdict.PASS, "");
        for (String field : fields) {
            if (field == null) {
                continue;
            }
            String normalized = Normalizer.normalize(field, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
            String text = SEPARATORS.matcher(normalized).replaceAll("");
            String hit = redLines.findFirst(text);
            if (hit != null && !hit.isEmpty()) {
                return new Result(Verdict.REJECT, hit);
            }
            if (contacts.contains(text) || MOBILE.matcher(text).find() || EMAIL.matcher(normalized).find()) {
                return new Result(Verdict.REJECT, CONTACT_REASON);
            }
            if (mode == Mode.MODERATED && result.verdict() == Verdict.PASS) {
                hit = review.findFirst(text);
                if (hit != null && !hit.isEmpty()) {
                    result = new Result(Verdict.REVIEW, hit);
                }
            }
        }
        return result;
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
