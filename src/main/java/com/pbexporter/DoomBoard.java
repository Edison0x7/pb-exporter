package com.pbexporter;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

/** Reads the Doom of Mokhaiotl statistics board. */
final class DoomBoard
{
	/** Interface group of the board. */
	static final int GROUP = 920;

	/** Component whose static children are "label, value, label, value, ...". */
	private static final int COMPONENT = 3;

	private DoomBoard()
	{
	}

	static List<String> readTexts(Client client)
	{
		Widget summary = client.getWidget(GROUP, COMPONENT);
		if (summary == null)
		{
			return null;
		}

		Widget[] children = summary.getStaticChildren();
		if (children == null)
		{
			return null;
		}

		List<String> texts = new ArrayList<>(children.length);
		for (Widget child : children)
		{
			String text = child == null ? null : child.getText();
			texts.add(text == null ? "" : Text.removeTags(text).replace(' ', ' ').trim());
		}
		return texts;
	}
}
