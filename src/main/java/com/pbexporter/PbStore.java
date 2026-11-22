package com.pbexporter;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

@Slf4j
final class PbStore
{
	private static final int VERSION = 1;

	private static final String FILE_NAME = "pbs.json";

	private final Filepath dir;
	private final Gson gson;
	private final Object lock = new Object();

	/** @param dir the plugin data directory, i.e. {@code Plugin#getPluginDirectory()} */
	PbStore(Filepath dir, Gson gson)
	{
		this.dir = dir;
		this.gson = gson;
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
		Filepath file = dir.joinSegment(FILE_NAME);

		try (BufferedReader reader = file.openBufferedReader())
		{
			PbFile data = gson.fromJson(reader, PbFile.class);
			if (data != null && data.players != null)
			{
				return data;
			}
			log.warn("PB Exporter: {} has an unexpected structure", FILE_NAME);
		}
		catch (NoSuchFileException e)
		{
			return new PbFile();
		}
		catch (JsonParseException e)
		{
			log.warn("PB Exporter: {} is not valid JSON: {}", FILE_NAME, e.toString());
		}

		// Only reached for broken content (a plain IOException is propagated
		// and the write is skipped, so we never throw away good data because
		// of e.g. a temporarily locked file). The data is rebuilt when the
		// Adventure Log / Alliance Log is opened again.
		return new PbFile();
	}

	private void save(PbFile data) throws IOException
	{
		if (!dir.exists())
		{
			dir.createDirectories();
		}

		Filepath file = dir.joinSegment(FILE_NAME);
		try (BufferedWriter writer = file.openBufferedWriter())
		{
			gson.toJson(data, writer);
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
