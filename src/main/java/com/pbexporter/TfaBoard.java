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
}
