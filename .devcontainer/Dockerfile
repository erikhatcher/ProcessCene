# Dev image for ProcessCene: JDK 21 + a virtual desktop reachable from a browser (noVNC).
# The source is NOT copied in; docker-compose.yml bind-mounts the repo at /workspace.
FROM eclipse-temurin:21.0.13.1_2-jdk-noble

ARG USERNAME=vscode
ARG UID=1000

RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
      # virtual display + browser access
      xvfb x11vnc novnc websockify openbox \
      # software OpenGL (JOGL has no GPU in Docker) and the X libraries JOGL loads
      libgl1 libglx-mesa0 libgl1-mesa-dri libglu1-mesa libegl1 \
      libxrender1 libxtst6 libxi6 libxxf86vm1 libxcursor1 libxrandr2 libxinerama1 libxext6 libxt6 \
      fontconfig fonts-dejavu-core \
      # tools
      git curl ca-certificates sudo procps \
    && rm -rf /var/lib/apt/lists/*

# Non-root user. The ubuntu base image ships a user at UID 1000; remove it so ours gets that UID.
RUN (userdel -r ubuntu 2>/dev/null || true) \
    && useradd --create-home --shell /bin/bash --uid ${UID} ${USERNAME} \
    && echo "${USERNAME} ALL=(ALL) NOPASSWD:ALL" > /etc/sudoers.d/${USERNAME}

# Mount points that become named volumes (see docker-compose.yml). Creating them here, owned by the user,
# makes Docker give the fresh volumes the same ownership.
RUN mkdir -p /workspace/build /workspace/.gradle /home/${USERNAME}/.gradle /tmp/.X11-unix \
    && chmod 1777 /tmp/.X11-unix \
    && chown -R ${USERNAME}:${USERNAME} /workspace /home/${USERNAME}/.gradle

COPY entrypoint.sh /usr/local/bin/entrypoint.sh
RUN chmod +x /usr/local/bin/entrypoint.sh

ENV DISPLAY=:1 \
    SCREEN_GEOMETRY=1920x1080x24 \
    LIBGL_ALWAYS_SOFTWARE=1 \
    GALLIUM_DRIVER=llvmpipe

USER ${USERNAME}
WORKDIR /workspace
EXPOSE 6080
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
CMD ["sleep", "infinity"]
