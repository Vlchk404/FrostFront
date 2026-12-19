"""Smoke test: launch the maven MCP over stdio and call its tools through the MCP client."""
import asyncio
import sys
from pathlib import Path

from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client

ROOT = Path(__file__).resolve().parents[2]
SERVER = ROOT / "tools" / "maven-mcp" / "server.py"


async def main():
    params = StdioServerParameters(command=sys.executable, args=["-B", str(SERVER)], env=None)
    async with stdio_client(params) as (r, w):
        async with ClientSession(r, w) as s:
            await s.initialize()
            tools = await s.list_tools()
            print("tools:", [t.name for t in tools.tools])
            res = await s.call_tool("surefire_report", {})
            print("surefire_report:", res.content[0].text[:400])
            res = await s.call_tool("server_status", {})
            print("server_status:", res.content[0].text[:300])

asyncio.run(main())
