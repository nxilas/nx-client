namespace NxLauncher
{
    /// <summary>Sprache der Oberfläche.</summary>
    internal static class L
    {
        public static bool English;

        public static string T(string de, string en)
        {
            return English ? en : de;
        }
    }
}
