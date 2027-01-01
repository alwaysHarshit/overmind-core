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

REM 1. List bursts
curl http://129.146.115.132:8090/bursts

REM 2. Fetch one complete burst (replace <burstId> with an ID from step 1)
curl http://129.146.115.132:8090/bursts/<burstId>