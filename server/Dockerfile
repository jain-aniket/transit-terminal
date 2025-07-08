# 1. Start from an official Python base image. 
# 'slim' is a smaller version, which is good for production.
# Use the recommended stable version, 3.11
FROM python:3.11-slim

# 2. Set the working directory inside the container.
# This is where our code will live.
WORKDIR /app

# 3. Copy the requirements file FIRST.
# This is a clever trick. Docker caches steps. If this file doesn't change,
# Docker won't re-install all the libraries every time you build, which saves a lot of time.
COPY requirements.txt .

# 4. Install the Python libraries.
RUN pip install --no-cache-dir -r requirements.txt

# 5. Copy the rest of your application code into the container.
COPY . .

# 6. Tell Docker what command to run when the container starts.
# We use gunicorn to run our Flask app.
# --bind 0.0.0.0:8080 : Listen on port 8080 on all network interfaces inside the container.
# server:app : Tell gunicorn to look in the file 'server.py' for a variable named 'app'.
CMD ["gunicorn", "--bind", "0.0.0.0:8080", "--workers", "3", "server:app"]