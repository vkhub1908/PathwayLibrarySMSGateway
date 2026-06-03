# 📱 SMS Kafka Gateway

Android app that consumes messages from **Confluent Cloud Kafka** and sends SMS.
No laptop needed. Works on WiFi or mobile data. Messages queue while phone is off.

```
Your system → Produce JSON to Confluent Cloud topic
                         ↓
              Phone polls Confluent REST Proxy (HTTPS)
                         ↓
                SmsManager sends SMS
```

---

## 🏗️ Step 1 — Set up Confluent Cloud (free)

1. Sign up at https://confluent.cloud  (free, no credit card)
2. Create a **Basic cluster** (free tier)
3. Create a **Topic** named `sms-gateway`  (or any name you like)
4. Go to **API Keys** → Create a **Cluster API Key** → save the key + secret
5. Go to **Cluster Settings** → copy the **REST endpoint URL**
   (looks like `https://pkc-xxxxx.us-east-1.aws.confluent.cloud:443`)

---

## ⚙️ Step 2 — Configure the app

Open `app/src/main/java/com/smsgateway/app/Config.java` and fill in:

```java
public static final String CONFLUENT_REST_URL = "https://pkc-xxxxx.us-east-1.aws.confluent.cloud:443";
public static final String API_KEY            = "YOUR_API_KEY";
public static final String API_SECRET         = "YOUR_API_SECRET";
public static final String TOPIC_NAME         = "sms-gateway";
public static final String CONSUMER_GROUP     = "android-sms-group";
public static final int    POLL_INTERVAL_MS   = 5000;  // poll every 5 seconds
```

---

## 🏗️ Step 3 — Build the APK

1. Open project in **Android Studio**
2. **Build → Build APK**
3. Install on your phone

---

## 🚀 Step 4 — Run

1. Open **SMS Kafka Gateway** on your phone
2. Tap **Start Gateway** → grant SMS permission
3. App connects to Confluent and starts polling

---

## 📨 Step 5 — Produce a message (trigger SMS)

Produce a JSON message to your Confluent topic from anywhere:

### Via Confluent Cloud UI (easiest test)
- Go to your topic → **Messages** tab → **Produce a new message**
- Value:
```json
{
  "numbers": ["+919876543210", "+911234567890"],
  "message": "Hello from Kafka!"
}
```

### Via curl (Confluent REST Proxy)
```bash
curl -X POST \
  https://pkc-xxxxx.us-east-1.aws.confluent.cloud:443/topics/sms-gateway \
  -H "Authorization: Basic $(echo -n 'API_KEY:API_SECRET' | base64)" \
  -H "Content-Type: application/vnd.kafka.json.v2+json" \
  -d '{
    "records": [{
      "value": {
        "numbers": ["+919876543210"],
        "message": "Hello from Kafka!"
      }
    }]
  }'
```

### Via Python (kafka-python or confluent-kafka)
```python
from confluent_kafka import Producer
import json

p = Producer({
    'bootstrap.servers': 'pkc-xxxxx.us-east-1.aws.confluent.cloud:9092',
    'security.protocol': 'SASL_SSL',
    'sasl.mechanisms': 'PLAIN',
    'sasl.username': 'API_KEY',
    'sasl.password': 'API_SECRET',
})

msg = {"numbers": ["+919876543210"], "message": "Hello!"}
p.produce('sms-gateway', json.dumps(msg).encode('utf-8'))
p.flush()
```

---

## 📌 Message Format

```json
{
  "numbers": ["+91XXXXXXXXXX", "+91YYYYYYYYYY"],
  "message": "Your SMS text here. Auto-split if over 160 chars."
}
```

| Field     | Type             | Required |
|-----------|------------------|----------|
| `numbers` | array of strings | ✅       |
| `message` | string           | ✅       |

---

## 📌 Notes

- **No laptop needed** — phone connects outbound to Confluent (HTTPS), no inbound ports needed
- **Works on mobile data** — not tied to WiFi or local IP
- **Messages queue** — if phone is off, messages wait in Confluent until phone polls again
- **Auto-restart** — service restarts automatically after phone reboot
- **Free tier** — Confluent free tier gives 5 GB/month storage, more than enough for SMS triggering
- **Poll interval** — default 5 seconds; set lower for faster response, higher to save battery
