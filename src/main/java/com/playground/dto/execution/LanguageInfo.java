package com.playground.dto.execution;

/**
 * Language metadata exposed to the UI.
 *
 * @param id         identifier used in requests (e.g. "java")
 * @param name       display name
 * @param version    detected toolchain version, or a reason it is unavailable
 * @param editorMode Monaco editor language id
 * @param available  whether the toolchain was found on this machine
 * @param template   starter code shown when the language is selected
 */
public record LanguageInfo(
        String id,
        String name,
        String version,
        String editorMode,
        boolean available,
        String template) {
}
