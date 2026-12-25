using System.Collections.Generic;
using System.Drawing;
using System.Windows.Forms;

namespace NxLauncher
{
    /// <summary>Merkt sich, wie Dinge mitwachsen, wenn das Fenster größer wird.</summary>
    internal sealed class Stretch
    {
        private sealed class Item
        {
            public Control Control;
            public Rectangle Start;
            public bool MoveX, MoveY, GrowX, GrowY;
        }

        private readonly List<Item> items = new List<Item>();

        /// <summary>move: rechts/unten festhalten. grow: breiter/höher werden.</summary>
        public void Add(Control control, bool moveX = false, bool moveY = false, bool growX = false, bool growY = false)
        {
            items.Add(new Item { Control = control, Start = control.Bounds, MoveX = moveX, MoveY = moveY, GrowX = growX, GrowY = growY });
        }

        /// <summary>Übernimmt eine neue Höhe, damit sie beim nächsten Verteilen bleibt.</summary>
        public void KeepHeight(Control control)
        {
            foreach (Item item in items)
            {
                if (item.Control == control)
                {
                    item.Start.Height = control.Height;
                }
            }
        }

        /// <summary>dx/dy: wie viel mehr Platz da ist als im kleinsten Fenster.</summary>
        public void Apply(int dx, int dy)
        {
            foreach (Item item in items)
            {
                Rectangle r = item.Start;
                item.Control.Bounds = new Rectangle(r.X + (item.MoveX ? dx : 0), r.Y + (item.MoveY ? dy : 0),
                    r.Width + (item.GrowX ? dx : 0), r.Height + (item.GrowY ? dy : 0));
            }
        }
    }
}
