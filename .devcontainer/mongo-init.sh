#!/usr/bin/env bash
# One-shot setup for the local MongoDB: initiate the single-node replica set and create the user mongot syncs with.
# Safe to re-run. Runs in the mongodb-community-server image (which has mongosh).
set -eu

HOST=mongod:27017
PASSWORD="$(cat /run/secrets/mongot_password)"

echo "Waiting for $HOST ..."
until mongosh --host "$HOST" --quiet --eval 'db.adminCommand({ping: 1}).ok' >/dev/null 2>&1; do sleep 1; done

mongosh --host "$HOST" --quiet --eval '
  try {
    rs.status();
    print("replica set already initiated");
  } catch (e) {
    printjson(rs.initiate({_id: "rs0", members: [{_id: 0, host: "'"$HOST"'"}]}));
  }
'

echo "Waiting for a primary ..."
until mongosh --host "$HOST" --quiet --eval 'db.hello().isWritablePrimary' 2>/dev/null | grep -q true; do sleep 1; done

mongosh --host "$HOST" --quiet --eval '
  const admin = db.getSiblingDB("admin");
  if (admin.getUser("mongotUser")) {
    print("mongotUser already exists");
  } else {
    admin.createUser({user: "mongotUser", pwd: "'"$PASSWORD"'", roles: ["searchCoordinator"]});
    print("created mongotUser");
  }
'

echo "MongoDB ready: mongodb://mongod:27017/?directConnection=true"
