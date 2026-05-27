FROM python:3.12-slim

ARG CMAKE_VERSION=4.2.1
ARG LIBOQS_VERSION=0.14.0
ARG EPA3_REPO=https://github.com/fbeta-GmbH/ePA3-Service-OpenSource.git
ARG EPA3_BRANCH=feature/epa-read

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PYTHONPATH=/opt/epa3:/service \
    EPA_DATA_DIR=/opt/epa3/app/data \
    OQS_INSTALL_PATH=/opt/liboqs \
    LD_LIBRARY_PATH=/opt/liboqs/lib

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
      git \
      build-essential \
      cmake \
      ninja-build \
      curl \
      ca-certificates \
      libssl-dev \
      pkg-config \
      libxml2-dev \
      libxslt1-dev \
    && rm -rf /var/lib/apt/lists/*

# Match install_dependencies.ps1: CMake 4.2.1.
RUN curl -fsSL "https://github.com/Kitware/CMake/releases/download/v${CMAKE_VERSION}/cmake-${CMAKE_VERSION}-linux-x86_64.tar.gz" \
      | tar -xz -C /opt \
    && ln -s "/opt/cmake-${CMAKE_VERSION}-linux-x86_64/bin/cmake" /usr/local/bin/cmake \
    && ln -s "/opt/cmake-${CMAKE_VERSION}-linux-x86_64/bin/ctest" /usr/local/bin/ctest \
    && cmake --version

# Match install_dependencies.ps1: build and install liboqs 0.14.0.
RUN git clone --depth 1 --branch "${LIBOQS_VERSION}" https://github.com/open-quantum-safe/liboqs.git /tmp/liboqs \
    && cmake -S /tmp/liboqs -B /tmp/liboqs/build \
      -GNinja \
      -DBUILD_SHARED_LIBS=ON \
      -DCMAKE_INSTALL_PREFIX=${OQS_INSTALL_PATH} \
    && cmake --build /tmp/liboqs/build --parallel \
    && cmake --install /tmp/liboqs/build \
    && rm -rf /tmp/liboqs

RUN git clone --depth 1 --branch "${EPA3_BRANCH}" "${EPA3_REPO}" /opt/epa3

WORKDIR /opt/epa3

# Match install_dependencies.ps1 for Python dependencies. The additional FastAPI/Uvicorn
# install is only for the thin HTTP wrapper in this project.
RUN python -m pip install --upgrade pip \
    && python -m pip install --group default \
    && python -m pip install \
      fastapi==0.115.6 \
      'uvicorn[standard]==0.34.0'

COPY wrapper.py /service/wrapper.py
COPY docker-entrypoint.sh /service/docker-entrypoint.sh
RUN chmod +x /service/docker-entrypoint.sh \
    && mkdir -p /opt/epa3/app/data

WORKDIR /service
EXPOSE 8095

ENTRYPOINT ["/service/docker-entrypoint.sh"]
CMD ["uvicorn", "wrapper:app", "--host", "0.0.0.0", "--port", "8095"]
