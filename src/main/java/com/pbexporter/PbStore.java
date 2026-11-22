package com.pbexporter;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.RuneLite;

@Slf4j
final class PbStore
{
	private static final int VERSION = 1;

	private final Path file;
	private final Gson gson;
	private final Object lock = new Object();

	PbStore(Path file, Gson gson)
	{
		this.file = file;
		this.gson = gson;
	}

	static Path defaultPath()
	{
		return RuneLite.RUNELITE_DIR.toPath()
			.resolve("pb-exporter")
			.resolve("pbs.json");
	}

	void replaceBosses(String nickname, Set<String> bosses, List<PbRecord> records) throws IOException
	{
		synchronized (lock)
		{
			PbFile data = load();

			PlayerPbs player = data.players.get(nickname);
			if (player == null)
			{
				player = new PlayerPbs();
				data.players.put(nickname, player);
			}
			if (player.personalBests == null)
			{
				player.personalBests = new ArrayList<>();
			}

			player.personalBests.removeIf(r -> r == null || bosses.contains(r.boss));
			player.personalBests.addAll(records);
			player.personalBests.sort((a, b) ->
				String.valueOf(a.boss).compareTo(String.valueOf(b.boss)));
			player.updatedAt = System.currentTimeMillis();

			save(data);
		}
	}

	List<PbRecord> read(String nickname) throws IOException
	{
		synchronized (lock)
		{
			PbFile data = load();
			for (Map.Entry<String, PlayerPbs> entry : data.players.entrySet())
			{
				PlayerPbs player = entry.getValue();
				if (entry.getKey().equalsIgnoreCase(nickname)
					&& player != null && player.personalBests != null)
				{
					return new ArrayList<>(player.personalBests);
				}
			}
			return new ArrayList<>();
		}
	}

	private PbFile load() throws IOException
	{
		if (!Files.exists(file))
		{
			return new PbFile();
		}

		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
		{
			PbFile data = gson.fromJson(reader, PbFile.class);
			if (data != null && data.players != null)
			{
				return data;
			}
			log.warn("PB Exporter: {} has an unexpected structure", file);
		}
		catch (JsonParseException e)
		{
			log.warn("PB Exporter: {} is not valid JSON: {}", file, e.toString());
		}

		backupBrokenFile();
		return new PbFile();
	}

	private void backupBrokenFile()
	{
		try
		{
			Path backup = file.resolveSibling(file.getFileName() + ".broken");
			Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
			log.warn("PB Exporter: the old file was moved to {}", backup);
		}
		catch (IOException e)
		{
			log.warn("PB Exporter: could not back up the broken file", e);
		}
	}

	private void save(PbFile data) throws IOException
	{
		Files.createDirectories(file.getParent());

		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8))
		{
			gson.toJson(data, writer);
		}

		try
		{
			Files.move(tmp, file,
				StandardCopyOption.REPLACE_EXISTING,
				StandardCopyOption.ATOMIC_MOVE);
		}
		catch (AtomicMoveNotSupportedException e)
		{
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static final class PbFile
	{
		int version = VERSION;
		Map<String, PlayerPbs> players = new LinkedHashMap<>();
	}

	private static final class PlayerPbs
	{
		@SerializedName("updated_at")
		long updatedAt;

		@SerializedName("personal_bests")
		List<PbRecord> personalBests = new ArrayList<>();
	}
}
