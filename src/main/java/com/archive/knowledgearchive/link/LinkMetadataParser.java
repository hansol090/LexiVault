package com.archive.knowledgearchive.link;

import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Set;
import java.util.stream.Collectors;

// HTML에서 미리보기 정보와 본문 텍스트를 뽑는 파서
// 대부분의 사이트는 카카오톡·슬랙 미리보기용 Open Graph 메타 태그(og:title 등)를 넣어 두므로 그것을 먼저 사용
@Component
public class LinkMetadataParser {

    // 보관할 본문 최대 길이 (10만 자)
    public static final int MAX_BODY_LENGTH = 100_000;

    // 본문에서 문단으로 모을 태그
    private static final Set<String> BLOCK_TAGS = Set.of("p", "h1", "h2", "h3", "h4", "li", "pre", "blockquote");

    // 본문이 아닌 부분 (메뉴·광고·스크립트 등)
    private static final String NOISE = "script, style, noscript, nav, header, footer, aside, form, iframe, svg, button";

    // 파싱 (pageUrl: 최종 주소, 사이트 이름이 없을 때 도메인으로 사용)
    public LinkMetadata parse(org.jsoup.nodes.Document html, String pageUrl) {
        String title = firstNonBlank(meta(html, "og:title"), meta(html, "twitter:title"), html.title());
        String description = firstNonBlank(
                meta(html, "og:description"), meta(html, "description"), meta(html, "twitter:description"));
        String siteName = firstNonBlank(meta(html, "og:site_name"), hostOf(pageUrl));
        String imageUrl = imageOf(html);
        String bodyText = bodyOf(html);
        return new LinkMetadata(
                cut(siteName, 200), cut(title, 500), cut(description, 1000), imageUrl, bodyText);
    }

    // <meta property="og:title" content="..."> 또는 <meta name="description" content="..."> 의 content 값
    private static String meta(org.jsoup.nodes.Document html, String key) {
        Element element = html.selectFirst("meta[property=\"" + key + "\"], meta[name=\"" + key + "\"]");
        return element == null ? null : element.attr("content").trim();
    }

    // 대표 이미지: 상대 주소면 절대 주소로 바꾸고, http(s)만 허용 (javascript:, data: 차단)
    private static String imageOf(org.jsoup.nodes.Document html) {
        Element element = html.selectFirst(
                "meta[property=\"og:image\"], meta[name=\"og:image\"], meta[name=\"twitter:image\"]");
        if (element == null) {
            return null;
        }
        String url = element.absUrl("content");
        return (url.startsWith("http://") || url.startsWith("https://")) && url.length() <= 2048 ? url : null;
    }

    // 본문 텍스트: 메뉴 등을 지우고 <article> → <main> → <body> 순으로 찾은 영역의 문단을 줄바꿈으로 이어 붙임
    private static String bodyOf(org.jsoup.nodes.Document html) {
        org.jsoup.nodes.Document copy = html.clone();
        copy.select(NOISE).remove();
        Element root = copy.selectFirst("article");
        if (root == null) {
            root = copy.selectFirst("main");
        }
        if (root == null) {
            root = copy.body();
        }
        if (root == null) {
            return "";
        }
        // 문단 단위로 모으되, 다른 문단 태그 안에 들어 있는 것은 건너뜀 (li 안의 p가 두 번 나오지 않게)
        String text = root.select(String.join(", ", BLOCK_TAGS)).stream()
                .filter(element -> element.parents().stream().noneMatch(p -> BLOCK_TAGS.contains(p.tagName())))
                .map(Element::text)
                .filter(line -> !line.isBlank())
                .collect(Collectors.joining("\n\n"));
        // 문단 태그가 없는 페이지는 영역 전체 글자
        if (text.isBlank()) {
            text = root.text();
        }
        return cut(text, MAX_BODY_LENGTH);
    }

    // 도메인 (www. 제외)
    private static String hostOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? null : host.replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // 처음으로 비어 있지 않은 값
    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    // 최대 길이로 자르기
    private static String cut(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
