# Pairing by server address and short code

The app connects in two ways. The first needs a small addition to your Worker.

## 1. Server address + short code (new)

The person types the server address and a short one-time code from the console. The phone asks that server for
its credentials over HTTPS. The secret is made by the server and comes back in the reply, so it is never typed,
pasted or shown, and an edited address cannot capture a secret: a different server just refuses the code.

```
POST {server}/api/v1/device/pair
Content-Type: application/json
(no signature headers: the phone has no secret yet)

{ "code": "ABCD1234", "name": "Samsung SM-A155F" }
```

Success, `200`:

```json
{ "deviceId": "<8-128 chars: A-Z a-z 0-9 _ ->", "secret": "<32-256 chars, no spaces>" }
```

Failure (the app shows a matching message for each):

| Reply | Meaning |
|---|---|
| `401/403/404` + `{"error":"INVALID_CODE"}` | wrong or already used |
| `401/410` + `{"error":"CODE_EXPIRED"}` | too old |
| `429` or `{"error":"TOO_MANY_ATTEMPTS"}` | rate limit |
| `404/405` without an error code | server has no such route: the app says to use the full code |

What the Worker must do:

- Console creates a code: 8+ random characters from `A-Z0-9`, stored with an expiry (10 minutes suggested), single use.
- `/device/pair` compares the code in constant time, deletes it on first use, creates the device and its secret
  exactly as the full-code flow does, and returns them. Count failed tries per IP and answer `429` after a few.
- Never log the secret or the code.

The app accepts the code with or without dashes or spaces, in any case.

## 2. Full code `NP1.…` (unchanged)

Still works with the current Worker. Use it until the endpoint above exists.

## Changing the server later

Settings > This device > Server > Change opens the same screen. The phone is paired again with the new address;
history and waiting messages stay.
