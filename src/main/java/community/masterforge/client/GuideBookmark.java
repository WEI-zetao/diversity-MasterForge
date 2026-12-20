package community.masterforge.client;

import com.google.common.hash.Hashing;
import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import community.masterforge.guide.BookDefinition;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

/** 每个客户端账号、存档或服务器、手册各保留一个阅读位置。 */
record GuideBookmark(String section, String page, int indexPage, int sectionPage, boolean sectionContents,
                     int bodyScroll, int structureLayer, String materialQuery, int catalogScroll) {
    private static final Gson JSON = new Gson();

    static Path file(Minecraft game, Identifier book) {
        var local = game.getSingleplayerServer();
        var remote = game.getCurrentServer();
        String world;
        if (local != null) {
            // 存档的显示名称可以重复，也可以在游戏内改名。
            world = "save:" + local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        } else if (remote != null && !remote.ip.isBlank()) {
            world = "server:" + remote.ip.toLowerCase(Locale.ROOT);
        } else {
            return null;
        }
        // 不把服务器地址、玩家标识或原始路径用作文件名。
        String key = game.getUser().getProfileId() + "\n" + world + "\n" + book;
        String name = Hashing.sha256().hashString(key, StandardCharsets.UTF_8).toString();
        return game.gameDirectory.toPath().resolve("config/masterforge/guide").resolve(name + ".json");
    }

    int findPage(BookDefinition book) {
        // 页名只在章节内唯一。数据包新增、删除或重排条目时，不能直接套用旧页码。
        var sections = book.sections();
        for (int i = 0; i < sections.size(); i++) {
            if (!sections.get(i).name().equals(section)) continue;
            int end = i + 1 < sections.size() ? sections.get(i + 1).firstPage() : book.pages().size();
            for (int j = sections.get(i).firstPage(); j < end; j++) {
                if (book.pages().get(j).id().equals(page)) return j;
            }
            break;
        }
        return -1;
    }

    static GuideBookmark read(Path file) {
        if (file == null) return null;
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > 16 * 1024) return null;
            var saved = JSON.fromJson(Files.readString(file), GuideBookmark.class);
            if (saved == null || saved.materialQuery == null || saved.materialQuery.length() > 32) return null;
            return saved;
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().warn("Ignoring unreadable workshop guide bookmark ({})", error.getClass().getSimpleName());
            return null;
        }
    }

    void write(Path file) {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "bookmark-", ".tmp");
            try {
                Files.writeString(temp, JSON.toJson(this));
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException | RuntimeException error) {
            // 本地配置目录不可写时仍应允许正常翻书和退出。
            LogUtils.getLogger().warn("Cannot save workshop guide bookmark ({})", error.getClass().getSimpleName());
        }
    }
}
