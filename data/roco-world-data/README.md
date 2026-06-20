# roco-world-data

Free, public JSON data for the Roco World reference app. Publish this folder as
a public GitHub repository named `roco-world-data`, then configure the app with:

`https://cdn.jsdelivr.net/gh/<your-github-name>/roco-world-data@main/merchant-feed.json`

## Publishing rules

- Add a current rotation only when its source can be opened by readers.
- Keep `verifiedAt` and `sourceUrl` on every current and historical rotation.
- Do not describe manually maintained data as an official real-time API.
- Use `Asia/Shanghai` timestamps in the format `yyyy-MM-ddTHH:mm:ss+0800`.
- Keep the required item fields: `name`, `price`, `category`, `recommendation`, and `note`.
- Allowed recommendations are: `\u5fc5\u4e70`, `\u63a8\u8350`, `\u6309\u9700`, and `\u8df3\u8fc7`.

## Feed shape

`merchant-feed.json` must contain `version`, `updatedAt`, `sourceName`, `sourceUrl`,
`current`, and `history`. The app rejects malformed data and retains the last valid cache.

`current.status` may be `active`, `upcoming`, `ended`, or `no_current`. A rotation with
an active, upcoming, or ended status must include `id`, `name`, `location`, `refresh`,
`startsAt`, `endsAt`, `verifiedAt`, `sourceUrl`, and at least one item.
