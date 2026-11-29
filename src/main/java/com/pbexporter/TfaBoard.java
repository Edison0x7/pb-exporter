package com.pbexporter;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;


final class TfaBoard
{
	/** Interface group of the Alliance Log. */
	static final int GROUP = 979;

	/** Component with the table texts as dynamic children. */
	private static final int COMPONENT = 34;

	/** Name under "The MVP is...": "-" on the Alliance Log in the lobby, a player name after a raid. */
	private static final int MVP_NAME = 37;

	private TfaBoard()
	{
	}

	static List<String> readTexts(Client client)
	{
		Widget table = client.getWidget(GROUP, COMPONENT);
		if (table == null)
		{
			return null;
		}

		Widget[] children = table.getChildren();
		if (children == null)
		{
			return null;
		}

		List<String> texts = new ArrayList<>(children.length);
		for (Widget child : children)
		{
			String text = child == null ? null : child.getText();
			texts.add(text == null ? "" : Text.removeTags(text).replace('\u00a0', ' ').trim());
		}
		return texts;
	}

	/**
	 * True for the end-of-raid board in the loot room: it uses the same interface,
	 * but shows the run that was just finished, not the personal bests.
	 */
	static boolean isRaidSummary(Client client)
	{
		Widget mvp = client.getWidget(GROUP, MVP_NAME);
		if (mvp == null || mvp.isHidden() || mvp.getText() == null)
		{
			return false;
		}
		String name = Text.removeTags(mvp.getText()).replace('\u00a0', ' ').trim();
		return !name.isEmpty() && !name.equals("-");
	}
}
