// Parseur et sérialiseur JSON minimal en C# 5 (zéro dépendance externe).
using System;
using System.Collections.Generic;
using System.Globalization;
using System.Text;

sealed class JsonObject
{
    readonly List<KeyValuePair<string, object>> entries = new List<KeyValuePair<string, object>>();

    public IList<KeyValuePair<string, object>> Entries
    {
        get { return entries; }
    }

    public bool ContainsKey(string key)
    {
        return IndexOf(key) >= 0;
    }

    public object Get(string key)
    {
        int index = IndexOf(key);
        return index >= 0 ? entries[index].Value : null;
    }

    public void Set(string key, object value)
    {
        int index = IndexOf(key);
        KeyValuePair<string, object> pair = new KeyValuePair<string, object>(key, value);
        if (index >= 0) entries[index] = pair;
        else entries.Add(pair);
    }

    public bool Remove(string key)
    {
        int index = IndexOf(key);
        if (index < 0) return false;
        entries.RemoveAt(index);
        return true;
    }

    public string GetString(string key)
    {
        return Get(key) as string;
    }

    public JsonObject GetObject(string key)
    {
        return Get(key) as JsonObject;
    }

    public List<object> GetArray(string key)
    {
        return Get(key) as List<object>;
    }

    public bool? GetBool(string key)
    {
        object value = Get(key);
        return value is bool ? (bool?)value : null;
    }

    int IndexOf(string key)
    {
        for (int i = 0; i < entries.Count; i++)
        {
            if (entries[i].Key == key) return i;
        }
        return -1;
    }
}

static class Json
{
    public static object Parse(string text)
    {
        if (text == null) throw new FormatException("JSON vide.");
        Parser parser = new Parser(text);
        object value = parser.ReadValue();
        parser.SkipWhitespace();
        if (!parser.AtEnd) throw new FormatException("Caractères inattendus en fin de JSON.");
        return value;
    }

    public static JsonObject ParseObject(string text)
    {
        JsonObject obj = Parse(text) as JsonObject;
        if (obj == null) throw new FormatException("Objet JSON attendu.");
        return obj;
    }

    public static string Format(object value)
    {
        StringBuilder sb = new StringBuilder();
        WriteValue(sb, value, 0);
        return sb.ToString();
    }

    static void WriteValue(StringBuilder sb, object value, int indent)
    {
        if (value == null)
        {
            sb.Append("null");
            return;
        }
        if (value is bool)
        {
            sb.Append((bool)value ? "true" : "false");
            return;
        }
        if (value is string)
        {
            WriteString(sb, (string)value);
            return;
        }
        if (value is int || value is long || value is double)
        {
            sb.Append(Convert.ToString(value, CultureInfo.InvariantCulture));
            return;
        }
        JsonObject obj = value as JsonObject;
        if (obj != null)
        {
            WriteObject(sb, obj, indent);
            return;
        }
        List<object> list = value as List<object>;
        if (list != null)
        {
            WriteArray(sb, list, indent);
            return;
        }
        throw new InvalidOperationException("Type JSON non supporté : " + value.GetType().Name);
    }

    static void WriteObject(StringBuilder sb, JsonObject obj, int indent)
    {
        if (obj.Entries.Count == 0)
        {
            sb.Append("{}");
            return;
        }
        sb.Append("{\n");
        for (int i = 0; i < obj.Entries.Count; i++)
        {
            if (i > 0) sb.Append(",\n");
            WriteIndent(sb, indent + 1);
            WriteString(sb, obj.Entries[i].Key);
            sb.Append(": ");
            WriteValue(sb, obj.Entries[i].Value, indent + 1);
        }
        sb.Append('\n');
        WriteIndent(sb, indent);
        sb.Append('}');
    }

    static void WriteArray(StringBuilder sb, List<object> list, int indent)
    {
        if (list.Count == 0)
        {
            sb.Append("[]");
            return;
        }
        sb.Append("[\n");
        for (int i = 0; i < list.Count; i++)
        {
            if (i > 0) sb.Append(",\n");
            WriteIndent(sb, indent + 1);
            WriteValue(sb, list[i], indent + 1);
        }
        sb.Append('\n');
        WriteIndent(sb, indent);
        sb.Append(']');
    }

    static void WriteIndent(StringBuilder sb, int level)
    {
        for (int i = 0; i < level; i++) sb.Append("  ");
    }

    static void WriteString(StringBuilder sb, string text)
    {
        sb.Append('"');
        foreach (char c in text)
        {
            switch (c)
            {
                case '"': sb.Append("\\\""); break;
                case '\\': sb.Append("\\\\"); break;
                case '\b': sb.Append("\\b"); break;
                case '\f': sb.Append("\\f"); break;
                case '\n': sb.Append("\\n"); break;
                case '\r': sb.Append("\\r"); break;
                case '\t': sb.Append("\\t"); break;
                default:
                    if (c < ' ') sb.Append("\\u").Append(((int)c).ToString("x4"));
                    else sb.Append(c);
                    break;
            }
        }
        sb.Append('"');
    }

    sealed class Parser
    {
        readonly string text;
        int pos;

        public Parser(string text)
        {
            this.text = text;
        }

        public bool AtEnd
        {
            get { return pos >= text.Length; }
        }

        public void SkipWhitespace()
        {
            while (pos < text.Length && char.IsWhiteSpace(text[pos])) pos++;
        }

        public object ReadValue()
        {
            SkipWhitespace();
            if (AtEnd) throw new FormatException("Fin inattendue du JSON.");
            char c = text[pos];
            if (c == '{') return ReadObject();
            if (c == '[') return ReadArray();
            if (c == '"') return ReadString();
            if (c == 't') { ExpectLiteral("true"); return true; }
            if (c == 'f') { ExpectLiteral("false"); return false; }
            if (c == 'n') { ExpectLiteral("null"); return null; }
            if (c == '-' || (c >= '0' && c <= '9')) return ReadNumber();
            throw new FormatException("Jeton JSON inattendu : « " + c + " ».");
        }

        JsonObject ReadObject()
        {
            Expect('{');
            JsonObject obj = new JsonObject();
            SkipWhitespace();
            if (TryConsume('}')) return obj;
            while (true)
            {
                SkipWhitespace();
                string key = ReadString();
                SkipWhitespace();
                Expect(':');
                obj.Set(key, ReadValue());
                SkipWhitespace();
                if (TryConsume(',')) continue;
                Expect('}');
                return obj;
            }
        }

        List<object> ReadArray()
        {
            Expect('[');
            List<object> list = new List<object>();
            SkipWhitespace();
            if (TryConsume(']')) return list;
            while (true)
            {
                list.Add(ReadValue());
                SkipWhitespace();
                if (TryConsume(',')) continue;
                Expect(']');
                return list;
            }
        }

        string ReadString()
        {
            Expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < text.Length)
            {
                char c = text[pos++];
                if (c == '"') return sb.ToString();
                if (c == '\\')
                {
                    if (AtEnd) throw new FormatException("Échappement JSON incomplet.");
                    char esc = text[pos++];
                    switch (esc)
                    {
                        case '"': sb.Append('"'); break;
                        case '\\': sb.Append('\\'); break;
                        case '/': sb.Append('/'); break;
                        case 'b': sb.Append('\b'); break;
                        case 'f': sb.Append('\f'); break;
                        case 'n': sb.Append('\n'); break;
                        case 'r': sb.Append('\r'); break;
                        case 't': sb.Append('\t'); break;
                        case 'u':
                            if (pos + 4 > text.Length) throw new FormatException("Séquence \\u invalide.");
                            string hex = text.Substring(pos, 4);
                            int code;
                            if (!int.TryParse(hex, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out code))
                                throw new FormatException("Séquence \\u invalide : " + hex);
                            pos += 4;
                            sb.Append((char)code);
                            break;
                        default:
                            throw new FormatException("Échappement JSON inconnu : \\" + esc);
                    }
                }
                else
                {
                    sb.Append(c);
                }
            }
            throw new FormatException("Chaîne JSON non fermée.");
        }

        object ReadNumber()
        {
            int start = pos;
            if (text[pos] == '-') pos++;
            ReadDigits();
            bool isFloat = false;
            if (pos < text.Length && text[pos] == '.')
            {
                isFloat = true;
                pos++;
                ReadDigits();
            }
            if (pos < text.Length && (text[pos] == 'e' || text[pos] == 'E'))
            {
                isFloat = true;
                pos++;
                if (pos < text.Length && (text[pos] == '+' || text[pos] == '-')) pos++;
                ReadDigits();
            }
            string raw = text.Substring(start, pos - start);
            if (!isFloat)
            {
                long integer;
                if (long.TryParse(raw, NumberStyles.Integer, CultureInfo.InvariantCulture, out integer))
                {
                    if (integer >= int.MinValue && integer <= int.MaxValue) return (int)integer;
                    return integer;
                }
            }
            double number;
            if (!double.TryParse(raw, NumberStyles.Float, CultureInfo.InvariantCulture, out number))
                throw new FormatException("Nombre JSON invalide : " + raw);
            return number;
        }

        void ReadDigits()
        {
            int start = pos;
            while (pos < text.Length && text[pos] >= '0' && text[pos] <= '9') pos++;
            if (pos == start) throw new FormatException("Chiffre attendu dans le nombre JSON.");
        }

        void Expect(char expected)
        {
            if (AtEnd || text[pos] != expected)
                throw new FormatException("Caractère « " + expected + " » attendu.");
            pos++;
        }

        bool TryConsume(char expected)
        {
            if (!AtEnd && text[pos] == expected)
            {
                pos++;
                return true;
            }
            return false;
        }

        void ExpectLiteral(string literal)
        {
            if (pos + literal.Length > text.Length || string.CompareOrdinal(text, pos, literal, 0, literal.Length) != 0)
                throw new FormatException("Mot-clé « " + literal + " » attendu.");
            pos += literal.Length;
        }
    }
}
