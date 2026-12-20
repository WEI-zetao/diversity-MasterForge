package community.masterforge.client;

import community.masterforge.guide.BookDefinition;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.resources.Identifier;

final class GuideBookmarkCheck {
    static void run() {
        var icon = Identifier.withDefaultNamespace("book");
        var page = new BookDefinition.Page("overview", "text", new BookDefinition.PageContent() {
            @Override public String title() { return "title"; }
            @Override public String text() { return "body"; }
        });
        // 两章可有同名页。前一章新增页面后，书签仍应定位到后一章。
        var book = new BookDefinition("title", BookDefinition.DEFAULT_BACKGROUND, List.of(
            new BookDefinition.Section("intro", "intro", icon, 0),
            new BookDefinition.Section("smeltery", "smeltery", icon, 2)
        ), List.of(page, new BookDefinition.Page("extra", "text", page.content()), page));
        var mark = new GuideBookmark("smeltery", "overview", 1, 2, true, 3, 1, "焦黑", 4);
        if (mark.findPage(book) != 2) throw new AssertionError("Bookmark after page insertion");
        if (new GuideBookmark("smeltery", "extra", 0, 0, false, 0, 0, "", 0).findPage(book) != -1)
            throw new AssertionError("Missing page must not resolve in another section");
        try {
            var dir = Files.createTempDirectory("masterforge-book-test-");
            var file = dir.resolve("test.json");
            try {
                if (GuideBookmark.read(file) != null) throw new AssertionError("First open");
                mark.write(file);
                if (!mark.equals(GuideBookmark.read(file))) throw new AssertionError("Bookmark round trip");
                Files.writeString(file, "{");
                if (GuideBookmark.read(file) != null) throw new AssertionError("Incomplete bookmark");
                mark.write(file);
                if (!mark.equals(GuideBookmark.read(file))) throw new AssertionError("Recovery after invalid bookmark");
            } finally {
                Files.deleteIfExists(file);
                Files.deleteIfExists(dir);
            }
        } catch (IOException error) {
            throw new AssertionError(error);
        }
        System.out.println("MASTERFORGE GUIDE BOOKMARK PASSED");
    }
}
