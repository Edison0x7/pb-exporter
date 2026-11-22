package com.pbexporter;

import java.util.Objects;

final class PbRecord
{
	final String boss;
	final String scale;
	final double time;

	PbRecord(String boss, String scale, double time)
	{
		this.boss = boss;
		this.scale = scale;
		this.time = time;
	}

	@Override
	public boolean equals(Object o)
	{
		if (this == o)
		{
			return true;
		}
		if (!(o instanceof PbRecord))
		{
			return false;
		}
		PbRecord other = (PbRecord) o;
		return Double.compare(time, other.time) == 0
			&& Objects.equals(boss, other.boss)
			&& Objects.equals(scale, other.scale);
	}

	@Override
	public int hashCode()
	{
		return Objects.hash(boss, scale, time);
	}

	@Override
	public String toString()
	{
		return boss + (scale == null ? "" : " " + scale) + "=" + time;
	}
}
