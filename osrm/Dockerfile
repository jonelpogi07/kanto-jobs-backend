# Self-hosted OSRM for Kanto-Jobs: car routing for Tarlac and the neighbouring provinces.
# The map is downloaded, clipped and prepared at build time, so the running server only loads small files.
# Rebuild (redeploy) every month or two to pick up new roads.

# 1. Download the Philippines extract and clip it to the service area.
FROM debian:bookworm-slim AS clip
RUN apt-get update \
 && apt-get install -y --no-install-recommends osmium-tool curl ca-certificates \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /data
ARG PBF_URL=https://download.geofabrik.de/asia/philippines-latest.osm.pbf
# minLng,minLat,maxLng,maxLat: Tarlac plus margins into Pampanga, Zambales, Nueva Ecija and Pangasinan.
ARG BBOX=119.9,14.7,121.2,16.1
RUN curl -fsSL -o ph.osm.pbf "$PBF_URL" \
 && osmium extract --bbox "$BBOX" --strategy complete_ways ph.osm.pbf -o region.osm.pbf \
 && rm ph.osm.pbf

# 2. Prepare the routing graph (multi-level Dijkstra).
FROM ghcr.io/project-osrm/osrm-backend:v5.27.1 AS build
WORKDIR /data
COPY --from=clip /data/region.osm.pbf /data/region.osm.pbf
RUN osrm-extract -p /opt/car.lua /data/region.osm.pbf \
 && osrm-partition /data/region.osrm \
 && osrm-customize /data/region.osrm \
 && rm /data/region.osm.pbf

# 3. Serve. Render sets $PORT.
FROM ghcr.io/project-osrm/osrm-backend:v5.27.1
COPY --from=build /data /data
EXPOSE 5000
CMD ["sh", "-c", "exec osrm-routed --algorithm mld --ip 0.0.0.0 --port ${PORT:-5000} --max-table-size 50 /data/region.osrm"]
