package in.hisab.assistant;

/** Implement this to use a different AI provider. */
interface AiParser {
    Parsed parse(String sentence);
}
