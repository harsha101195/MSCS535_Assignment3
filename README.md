# Application Layer Protection and One Time Pad Encryption

## Prerequisites
Make sure Java is installed on your system.

Check with:

```
java -version
javac -version
```

Java 11 or newer is recommended.

---

## How to Run the Application Layer Protection Server

### 1. Navigate to the project folder
Open a terminal and move to the directory containing the Java file.

```
cd path/to/project
```

### 2. Compile the code

```
javac AppLayerProtectionDemo.java
```

### 3. Start the server

```
java AppLayerProtectionDemo
```

You should see:

```
Server running on http://localhost:8080
```

Keep this terminal open while testing.

---

## Testing the Endpoint

The server exposes a POST endpoint:

```
/api/comment
```

### Using curl

Run the following commands in a new terminal

```
curl -i -X POST http://localhost:8080/api/comment -H "Content-Type: application/json" -d '{"comment":"Hello!"}'
```

Expected response:

```
Comment accepted (len=18)
```

To see rate limiting in action, do the following:

```
for i in {1..70}; do curl -X POST http://localhost:8080/api/comment -H "Content-Type: application/json" \
-d '{"comment":"rate limiting test"}';
```

## Running the One Time Pad Encryption Code

### Compile

```
javac OneTimePadDemo.java
```

### Run

```
java OneTimePadDemo
```

The program will generate a random key, encrypt the message "MY NAME IS UNKNOWN", and then decrypt it to verify correctness.

Each execution produces a different key and ciphertext because the key is randomly generated.

---

