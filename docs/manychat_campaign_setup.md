# ManyChat + WhatsApp campaign setup (GODS)

## Current state

The backend integration is intentionally disabled by default (`MANYCHAT_ENABLED=false`). It does not send messages or spend Wallet balance. It only looks up the owner by the tenant's verified WhatsApp phone (falling back to the account phone), checks WhatsApp opt-in plus the campaign consent field, and adds/removes lifecycle tags. Any ManyChat error is logged and does not fail registration, trial activation, or payment processing.

Enabling the integration also requires a ManyChat API key and API access on the account. Never commit the key; set it as the deployment secret `MANYCHAT_API_KEY` only after configuring the items below.

## Create these ManyChat items

1. Create a **Boolean** custom user field named `GODS_WHATSAPP_ONBOARDING_OPT_IN`.
2. Create the tags `GODS_TRIAL_START`, `GODS_TRIAL_ACTIVE`, `GODS_SUBSCRIPTION_ACTIVE`, and `GODS_TRIAL_STOPPED`.
3. Create a seven-day onboarding flow triggered by `GODS_TRIAL_START`. Before each scheduled message, check that `GODS_TRIAL_ACTIVE` is present and `GODS_SUBSCRIPTION_ACTIVE` is absent. Stop on opt-out and remove the active tag when the contact opts out.
4. Ask for a separate, explicit WhatsApp marketing opt-in before setting `GODS_WHATSAPP_ONBOARDING_OPT_IN=true`. Meta's WhatsApp opt-in (`optin_whatsapp`) is also required by the backend. Do not infer consent from a booking, account creation, or an incoming support message.
5. Keep promotional/campaign sends behind WhatsApp's approved template and consent requirements. The seven-day trial education flow can be built now, but actual sends must follow the account's messaging rules and available balance.

## Seven-day trial education sequence

- Day 0: Welcome to GODS; sign in and complete business profile.
- Day 1: Configure services, duration, and pricing.
- Day 2: Add barbers and assign schedules.
- Day 3: Set booking availability and test a reservation.
- Day 4: Add customers and record a sale.
- Day 5: Configure promotions and rewards.
- Day 6: Review bookings, sales, and the launch checklist; invite the owner to choose a plan.

The app backend starts/stops the lifecycle tags when trial/subscription state changes. The text and schedule are configured in ManyChat, and each step must re-check that the trial is active before sending.

## Video campaign map (separate entry flows)

- Video 1: B2B flow for salon/barbershop owners: learn about GODS, request a demo, then start a trial. Track the source as `VIDEO_1_B2B` in ManyChat.
- Video 2: B2C customer flow for booking. Track as `VIDEO_2_B2C`.
- Video 3: A separate B2C customer entry flow for booking. Track as `VIDEO_3_B2C`.

Keep the two customer-video entry flows separate for attribution, while routing both to the same booking assistance logic. Do not start a trial onboarding sequence for B2C customers. Campaigns to people who have not opted in must not be sent.

## Backend settings

```dotenv
MANYCHAT_ENABLED=false
MANYCHAT_API_KEY=
MANYCHAT_API_BASE_URL=https://api.manychat.com
MANYCHAT_WHATSAPP_OPT_IN_FIELD=GODS_WHATSAPP_ONBOARDING_OPT_IN
MANYCHAT_TRIAL_START_TAG=GODS_TRIAL_START
MANYCHAT_TRIAL_ACTIVE_TAG=GODS_TRIAL_ACTIVE
MANYCHAT_SUBSCRIPTION_ACTIVE_TAG=GODS_SUBSCRIPTION_ACTIVE
MANYCHAT_TRIAL_STOPPED_TAG=GODS_TRIAL_STOPPED
```

Leave the integration disabled until the API key is provisioned, the field/tags exist, and consent capture is live. When enabled, a newly created trial adds `GODS_TRIAL_ACTIVE` and retriggers `GODS_TRIAL_START` for an opted-in matching contact. A paid active subscription removes trial tags and adds `GODS_SUBSCRIPTION_ACTIVE`. Expired, suspended, cancelled, or otherwise inactive subscriptions remove trial tags and apply `GODS_TRIAL_STOPPED`.

## Flujo de consentimiento y copys

Create this as a draft first. The field is for the salon/barbershop owner onboarding sequence only. Do not set it to true during account creation unless the person has actively accepted the WhatsApp messaging consent.

### Entry and consent

- Entry: owner arrives from Video 1 / the B2B lead route and sends a message or taps the consent prompt.
- Message: “¡Hola! Gracias por tu interés en GODS. ¿Aceptas recibir por WhatsApp información sobre la demo y la configuración inicial de tu negocio? Puedes dejar de recibirla cuando quieras.”
- Button “Sí, acepto”: set the GODS_WHATSAPP_ONBOARDING_OPT_IN field to True. Continue to the GODS demo / trial information.
- Button “No, gracias”: leave the field False (or unset), end this promotional/onboarding flow, and provide no scheduled follow-ups. Keep normal replies to questions inside the permitted WhatsApp messaging window.
- Only after the owner has opted in and the backend creates the trial should GODS_TRIAL_START start the 7-day owner sequence.

### Owner trial sequence (Video 1 / B2B)

Draft these as WhatsApp template messages for approval before using them after the 24-hour user messaging window. Put a condition before every message: GODS_TRIAL_ACTIVE exists, GODS_SUBSCRIPTION_ACTIVE does not exist, and the owner has not opted out.

- Day 0 — Welcome: “¡Bienvenido a GODS! Empieza completando el perfil de tu negocio. Cuando lo tengas, responde LISTO y seguimos con la configuración.”
- Day 1 — Services: “Hoy configura tus servicios, duración y precios en GODS. Así tus clientes podrán elegir lo que necesitan al reservar.”
- Day 2 — Team: “Agrega a tus barberos y sus horarios para que GODS muestre disponibilidad real.”
- Day 3 — Bookings: “Revisa tus horarios disponibles y crea una reserva de prueba para recorrer el proceso completo.”
- Day 4 — Customers and sales: “Registra un cliente y una venta de prueba para familiarizarte con el control del negocio.”
- Day 5 — Promotions: “Explora promociones y recompensas; déjalas listas para cuando quieras activarlas.”
- Day 6 — Review: “Ya casi terminas la prueba. Revisa reservas, equipo y ventas; si quieres continuar usando GODS, consulta los planes desde tu cuenta.”

These are copy drafts, not approved templates. Keep promotional claims out until verified, and do not promise results or discounts that are not configured.

### Video 2 and Video 3 (B2C customers)

Build separate entry flows and preserve source attribution as VIDEO_2_B2C and VIDEO_3_B2C. Both may route to shared booking assistance after the source tag is recorded. Do not apply the owner trial tags or send owner onboarding to these contacts. Obtain a separate explicit consent before sending promotional updates; answer a user's booking request as a service conversation within the allowed window.

### Activation guardrails

- Do not publish or turn on the flows until the final message templates are approved and the consent path is verified.
- After 24 hours from the customer's last message, use an approved WhatsApp message template; a delay does not reopen the window.
- Test the draft with an internal opted-in contact. Verify the consent field, tag entry, opt-out, trial stop, and paid-subscription stop before any live send.
- Current Wallet balance is USD 0, so wait to test outbound messages until the balance and minimum top-up are available.

## Activation checklist

1. Configure the custom field, tags, and flow in ManyChat.
2. Add explicit consent capture and store it in the custom Boolean field.
3. Obtain an API token with only the required subscriber lookup and tag permissions.
4. Save the token as a deployment secret; set `MANYCHAT_ENABLED=true` in the backend environment.
5. Test with an opted-in internal contact and verify tags only. Then test opt-out and paid-state stops. Do not test by sending a bulk or promotional campaign.
6. Once the wallet can be funded and templates/consent are ready, test one permitted message before scheduling campaigns.
