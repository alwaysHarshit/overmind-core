# List connected phones
curl http://localhost:8090/nodes

# Speak on phone
curl -X POST http://localhost:8090/nodes/oppo-f1/cmd \
  -H "Content-Type: application/json" \
  -d '{"action":"SPEAK","params":{"text":"Testing one two three"}}'

# Take a snapshot
curl -X POST http://localhost:8090/nodes/oppo-f1/cmd \
  -H "Content-Type: application/json" \
  -d '{"action":"SNAPSHOT","params":{}}'

# List saved JPEGs
curl http://localhost:8090/snapshots
```[cite: 1]