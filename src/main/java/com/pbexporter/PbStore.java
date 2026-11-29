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
import java.util.Objects;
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
			player.personalBests.sort(PbStore::compare);
			player.updatedAt = System.currentTimeMillis();

			save(data);
		}
	}

	/**
	 * Adds records without removing anything: a scale is only overwritten when
	 * the new time is better (lower) than the stored one. Used for boards that
	 * may show a single run (e.g. the TFA end-of-raid screen) instead of the PBs.
	 *
	 * @return the records that were actually added or improved
	 */
	List<PbRecord> mergeBest(String nickname, List<PbRecord> records) throws IOException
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
			player.personalBests.removeIf(r -> r == null);

			List<PbRecord> changed = new ArrayList<>();
			for (PbRecord record : records)
			{
				PbRecord stored = null;
				for (PbRecord r : player.personalBests)
				{
					if (Objects.equals(r.boss, record.boss) && Objects.equals(r.scale, record.scale))
					{
						stored = r;
						break;
					}
				}

				if (stored != null && stored.time > 0 && stored.time <= record.time)
				{
					continue;
				}

				if (stored != null)
				{
					player.personalBests.remove(stored);
				}
				player.personalBests.add(record);
				changed.add(record);
			}

			if (changed.isEmpty())
			{
				return changed;
			}

			player.personalBests.sort(PbStore::compare);
			player.updatedAt = System.currentTimeMillis();
			save(data);
			return changed;
		}
	}

	/** Boss name, then scale: no scale, solo, 2 players, 3 players, ..., anything else. */
	private static int compare(PbRecord a, PbRecord b)
	{
		int byBoss = String.valueOf(a.boss).compareTo(String.valueOf(b.boss));
		if (byBoss != 0)
		{
			return byBoss;
		}
		return Integer.compare(scaleOrder(a.scale), scaleOrder(b.scale));
	}

	private static int scaleOrder(String scale)
	{
		if (scale == null)
		{
			return -1;
		}
		if (scale.equals("solo"))
		{
			return 0;
		}
		int end = 0;
		while (end < scale.length() && Character.isDigit(scale.charAt(end)))
		{
			end++;
		}
		if (end == 0 || end > 6)
		{
			return Integer.MAX_VALUE;
		}
		return Integer.parseInt(scale.substring(0, end));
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

	/**
	 * Stores a numeric record (higher is better) unless the stored one is already
	 * higher or equal.
	 *
	 * @return true if the value was stored
	 */
	boolean mergeMaxStat(String nickname, String key, int value) throws IOException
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
			if (player.stats == null)
			{
				player.stats = new LinkedHashMap<>();
			}

			Integer stored = player.stats.get(key);
			if (stored != null && stored >= value)
			{
				return false;
			}

			player.stats.put(key, value);
			player.updatedAt = System.currentTimeMillis();
			save(data);
			return true;
		}
	}

	/** Stats of the given player (name compared ignoring case), empty if there are none. */
	Map<String, Integer> readStats(String nickname) throws IOException
	{
		synchronized (lock)
		{
			PbFile data = load();
			for (Map.Entry<String, PlayerPbs> entry : data.players.entrySet())
			{
				PlayerPbs player = entry.getValue();
				if (entry.getKey().equalsIgnoreCase(nickname)
					&& player != null && player.stats != null)
				{
					return new LinkedHashMap<>(player.stats);
				}
			}
			return new LinkedHashMap<>();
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

		/** Records that are not times, e.g. "doom_deepest_delve": 24. Higher is better. */
		Map<String, Integer> stats = new LinkedHashMap<>();
	}
}
