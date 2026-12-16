# Changelog - Zahab MCP Integration and Currency Symbols

## December 16, 2026
- **Zahab MCP Live Rates Integration**: Ensured `ZahabClient` uses the live `https://www.zahabprice.com/mcp` endpoint with the correct tool calls (`get_gold_price` & `get_silver_price`) for all selected market countries.
- **Dynamic Screen Currency**: Updated the Wealth & Assets screen to dynamically display `uiState.marketCurrency` (e.g. EGP, SAR, AED, USD, GBP, etc.) across rate cards, valuation displays, and tooltips.
