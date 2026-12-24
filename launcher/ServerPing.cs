using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace NxLauncher
{
    internal sealed class ServerStatus
    {
        public int Online;
        public int Max;
        public long Ping;

        /// <summary>Logo als PNG oder null.</summary>
        public byte[] Icon;
    }

    /// <summary>Fragt Spielerzahl und Ping ab, so wie die Serverliste im Spiel.</summary>
    internal static class ServerPing
    {
        private const int TimeoutMs = 4000;

        /// <summary>Gibt null zurück, wenn der Server nicht antwortet.</summary>
        public static Task<ServerStatus> Query(string address)
        {
            return Task.Run(() =>
            {
                try
                {
                    return QueryNow(address);
                }
                catch (Exception)
                {
                    return null;
                }
            });
        }

        private static ServerStatus QueryNow(string address)
        {
            string host = address;
            int port = 25565;
            int colon = address.LastIndexOf(':');
            if (colon > 0)
            {
                host = address.Substring(0, colon);
                port = int.Parse(address.Substring(colon + 1));
            }
            else
            {
                Srv.Resolve(ref host, ref port);
            }

            using (var client = new TcpClient())
            {
                IAsyncResult connect = client.BeginConnect(host, port, null, null);
                if (!connect.AsyncWaitHandle.WaitOne(TimeoutMs))
                {
                    return null;
                }
                client.EndConnect(connect);
                client.ReceiveTimeout = TimeoutMs;
                client.SendTimeout = TimeoutMs;
                NetworkStream stream = client.GetStream();

                var hello = new List<byte>();
                WriteVarInt(hello, 0);
                WriteVarInt(hello, -1);
                byte[] name = Encoding.UTF8.GetBytes(host);
                WriteVarInt(hello, name.Length);
                hello.AddRange(name);
                hello.Add((byte)(port >> 8));
                hello.Add((byte)port);
                WriteVarInt(hello, 1);

                var packet = new List<byte>();
                WriteVarInt(packet, hello.Count);
                packet.AddRange(hello);
                packet.Add(1);
                packet.Add(0);

                Stopwatch watch = Stopwatch.StartNew();
                stream.Write(packet.ToArray(), 0, packet.Count);
                ReadVarInt(stream);
                long ping = watch.ElapsedMilliseconds;
                ReadVarInt(stream);
                int length = ReadVarInt(stream);
                if (length <= 0 || length > 1000000)
                {
                    return null;
                }
                var data = new byte[length];
                int offset = 0;
                while (offset < length)
                {
                    int read = stream.Read(data, offset, length - offset);
                    if (read <= 0)
                    {
                        return null;
                    }
                    offset += read;
                }

                var json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue };
                var root = json.Deserialize<Dictionary<string, object>>(Encoding.UTF8.GetString(data));
                var players = (Dictionary<string, object>)root["players"];
                object icon;
                root.TryGetValue("favicon", out icon);
                return new ServerStatus
                {
                    Online = Convert.ToInt32(players["online"]),
                    Max = Convert.ToInt32(players["max"]),
                    Ping = ping,
                    Icon = ReadIcon(icon as string)
                };
            }
        }

        /// <summary>Das Logo steht als "data:image/png;base64,..." in der Antwort.</summary>
        private static byte[] ReadIcon(string text)
        {
            const string start = "data:image/png;base64,";
            if (text == null || !text.StartsWith(start, StringComparison.Ordinal))
            {
                return null;
            }
            try
            {
                return Convert.FromBase64String(text.Substring(start.Length).Replace("\n", ""));
            }
            catch (FormatException)
            {
                return null;
            }
        }

        private static void WriteVarInt(List<byte> target, int value)
        {
            uint rest = unchecked((uint)value);
            while (rest >= 0x80)
            {
                target.Add((byte)(rest & 0x7F | 0x80));
                rest >>= 7;
            }
            target.Add((byte)rest);
        }

        private static int ReadVarInt(Stream stream)
        {
            int result = 0;
            for (int shift = 0; shift < 35; shift += 7)
            {
                int next = stream.ReadByte();
                if (next < 0)
                {
                    throw new EndOfStreamException();
                }
                result |= (next & 0x7F) << shift;
                if ((next & 0x80) == 0)
                {
                    return result;
                }
            }
            throw new InvalidDataException();
        }

        /// <summary>Viele Server leiten ihre Adresse über einen SRV-Eintrag weiter.</summary>
        private static class Srv
        {
            private const ushort TypeSrv = 33;

            [StructLayout(LayoutKind.Sequential)]
            private struct Record
            {
                public IntPtr Next;
                public IntPtr Name;
                public ushort Type;
                public ushort DataLength;
                public uint Flags;
                public uint Ttl;
                public uint Reserved;
                public IntPtr Target;
                public ushort Priority;
                public ushort Weight;
                public ushort Port;
                public ushort Pad;
            }

            [DllImport("dnsapi.dll", EntryPoint = "DnsQuery_W", CharSet = CharSet.Unicode, ExactSpelling = true)]
            private static extern int DnsQuery(string name, ushort type, uint options, IntPtr extra,
                out IntPtr results, IntPtr reserved);

            [DllImport("dnsapi.dll")]
            private static extern void DnsRecordListFree(IntPtr list, int freeType);

            public static void Resolve(ref string host, ref int port)
            {
                IntPtr list;
                if (DnsQuery("_minecraft._tcp." + host, TypeSrv, 0, IntPtr.Zero, out list, IntPtr.Zero) != 0)
                {
                    return;
                }
                try
                {
                    IntPtr current = list;
                    while (current != IntPtr.Zero)
                    {
                        // Andere Einträge können kürzer sein, deshalb zuerst nur den Typ lesen.
                        ushort type = (ushort)Marshal.ReadInt16(current, IntPtr.Size * 2);
                        if (type == TypeSrv)
                        {
                            var record = (Record)Marshal.PtrToStructure(current, typeof(Record));
                            host = Marshal.PtrToStringUni(record.Target);
                            port = record.Port;
                            return;
                        }
                        current = Marshal.ReadIntPtr(current);
                    }
                }
                finally
                {
                    DnsRecordListFree(list, 1);
                }
            }
        }
    }
}
